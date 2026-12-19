package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.OfferDTO;
import com.relieflink.dto.OfferWithdrawalRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.dto.ResourceOfferDetailsDTO;
import com.relieflink.dto.ResourceOfferRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class ResourceOfferServiceImpl implements ResourceOfferService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
		"createdAt",
		"availableUntil",
		"resourceName",
		"quantity"
	);

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private PartnerVerificationService partnerVerificationService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional
	public ResourceOfferDetailsDTO createOffer(String partnerEmail, ResourceOfferRequest request) {
		PartnerOrganization verifiedPartner = partnerVerificationService.requireVerifiedPartner(partnerEmail);
		OfferValidationSupport.validateRequest(request);

		String category = NeedValidationSupport.validateCategory(request.getCategory());
		MeasurementUnit unit = NeedValidationSupport.validateUnit(request.getUnit());
		BigDecimal quantity = NeedValidationSupport.validateQuantity(request.getQuantity(), unit);

		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(verifiedPartner);
		offer.setResourceName(request.getResourceName().trim());
		offer.setCategory(category);
		offer.setQuantity(quantity);
		offer.setUnit(unit.name());
		offer.setArea(request.getArea().trim());
		offer.setPickupLatitude(request.getPickupLatitude());
		offer.setPickupLongitude(request.getPickupLongitude());
		offer.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
		offer.setAvailableFrom(request.getAvailableFrom());
		offer.setAvailableUntil(request.getAvailableUntil());
		offer.setStatus(OfferStatus.AVAILABLE);

		ResourceOffer saved = resourceOfferRepo.saveAndFlush(offer);
		auditService.recordEvent(
			verifiedPartner.getUser(),
			OfferValidationSupport.ENTITY_TYPE_OFFER,
			saved.getId(),
			"OFFER_CREATED",
			"Published offer '" + saved.getResourceName() + "' (" + saved.getQuantity() + " " + saved.getUnit()
				+ " " + saved.getCategory() + ") for area '" + saved.getArea() + "'."
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getArea()),
			NotificationType.OFFER_PUBLISHED,
			NotificationSeverity.INFO,
			"New resource offer published",
			"Partner '" + verifiedPartner.getName() + "' published '" + saved.getResourceName()
				+ "' (" + saved.getQuantity() + " " + saved.getUnit() + " " + saved.getCategory() + ").",
			OfferValidationSupport.ENTITY_TYPE_OFFER,
			saved.getId(),
			"OFFER_PUBLISHED:" + saved.getId()
		);

		List<AuditEventDTO> history = auditService.getEntityHistory(OfferValidationSupport.ENTITY_TYPE_OFFER, saved.getId());
		return OfferValidationSupport.toDetailsDTO(saved, BigDecimal.ZERO, BigDecimal.ZERO, history, false);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<OfferDTO> getMyOffers(
			String partnerEmail,
			String search,
			String category,
			String unit,
			String area,
			OfferStatus status,
			LocalDateTime from,
			LocalDateTime to,
			int page,
			int size,
			String sort) {
		PartnerOrganization org = loadOwnedOrganization(partnerEmail);
		validatePageAndDates(page, size, from, to);

		Sort sortOrder = parseSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;
		String normalizedUnit = (unit != null && !unit.isBlank())
			? NeedValidationSupport.validateUnit(unit).name()
			: null;

		Specification<ResourceOffer> spec = buildPartnerSpecification(
			org.getId(),
			search,
			normalizedCategory,
			normalizedUnit,
			area,
			status,
			from,
			to
		);

		Page<ResourceOffer> resultPage = resourceOfferRepo.findAll(spec, pageable);
		List<OfferDTO> content = resultPage.getContent().stream()
			.map(offer -> {
				QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
				return OfferValidationSupport.toOfferDTO(
					offer,
					summary.getActiveReservedQuantity(),
					summary.getVerifiedDeliveredQuantity(),
					false
				);
			})
			.toList();

		return toPagedResponse(resultPage, content);
	}

	@Override
	@Transactional(readOnly = true)
	public ResourceOfferDetailsDTO getMyOfferById(String partnerEmail, Long offerId) {
		PartnerOrganization org = loadOwnedOrganization(partnerEmail);
		ResourceOffer offer = resourceOfferRepo.findOwnedDetailsById(offerId, org.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found with id: " + offerId));

		QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
		List<AuditEventDTO> history = auditService.getEntityHistory(OfferValidationSupport.ENTITY_TYPE_OFFER, offer.getId());
		return OfferValidationSupport.toDetailsDTO(
			offer,
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			history,
			false
		);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResourceOfferDetailsDTO updateOffer(String partnerEmail, Long offerId, ResourceOfferRequest request) {
		PartnerOrganization verifiedPartner = partnerVerificationService.requireVerifiedPartner(partnerEmail);
		ResourceOffer offer = resourceOfferRepo.findOwnedByIdForUpdate(offerId, verifiedPartner.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found with id: " + offerId));

		if (offer.getStatus() == OfferStatus.EXPIRED
				|| offer.getStatus() == OfferStatus.WITHDRAWN
				|| offer.getStatus() == OfferStatus.EXHAUSTED) {
			throw new ConflictException("Offers in status " + offer.getStatus().name() + " cannot be edited.");
		}

		OfferValidationSupport.validateRequest(request);
		String reqName = request.getResourceName().trim();
		String reqCategory = NeedValidationSupport.validateCategory(request.getCategory());
		MeasurementUnit reqUnit = NeedValidationSupport.validateUnit(request.getUnit());
		BigDecimal reqQty = NeedValidationSupport.validateQuantity(request.getQuantity(), reqUnit);
		String reqArea = request.getArea().trim();
		String reqDesc = request.getDescription() != null ? request.getDescription().trim() : null;

		QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
		BigDecimal reservedQty = summary.getActiveReservedQuantity();
		BigDecimal deliveredQty = summary.getVerifiedDeliveredQuantity();
		BigDecimal committedQty = reservedQty.add(deliveredQty);

		if (committedQty.compareTo(BigDecimal.ZERO) > 0) {
			if (!offer.getCategory().equals(reqCategory)
					|| !offer.getUnit().equals(reqUnit.name())
					|| !offer.getArea().equals(reqArea)) {
				throw new ConflictException(
					"Offers with active allocations or verified deliveries cannot change category, unit, or area."
				);
			}
			if (reqQty.compareTo(committedQty) < 0) {
				throw new ConflictException(
					"Offered quantity cannot be reduced below existing active reservations and verified deliveries ("
					+ committedQty + " " + offer.getUnit() + ")."
				);
			}
			if ((offer.getAvailableFrom() != null && request.getAvailableFrom().isAfter(offer.getAvailableFrom()))
					|| (offer.getAvailableUntil() != null && request.getAvailableUntil().isBefore(offer.getAvailableUntil()))) {
				throw new ConflictException(
					"Availability window cannot be narrowed while active commitments exist."
				);
			}
		}

		BigDecimal previousQty = offer.getQuantity();
		boolean quantityChanged = previousQty.compareTo(reqQty) != 0;
		boolean nonQuantityChanged = !offer.getResourceName().equals(reqName)
			|| !offer.getCategory().equals(reqCategory)
			|| !offer.getUnit().equals(reqUnit.name())
			|| !offer.getArea().equals(reqArea)
			|| !Objects.equals(offer.getDescription(), reqDesc)
			|| !Objects.equals(offer.getAvailableFrom(), request.getAvailableFrom())
			|| !Objects.equals(offer.getAvailableUntil(), request.getAvailableUntil());

		offer.setResourceName(reqName);
		offer.setCategory(reqCategory);
		offer.setQuantity(reqQty);
		offer.setUnit(reqUnit.name());
		offer.setArea(reqArea);
		offer.setPickupLatitude(request.getPickupLatitude());
		offer.setPickupLongitude(request.getPickupLongitude());
		offer.setDescription(reqDesc);
		offer.setAvailableFrom(request.getAvailableFrom());
		offer.setAvailableUntil(request.getAvailableUntil());

		ResourceOffer saved = resourceOfferRepo.saveAndFlush(offer);

		if (quantityChanged) {
			auditService.recordEvent(
				verifiedPartner.getUser(),
				OfferValidationSupport.ENTITY_TYPE_OFFER,
				saved.getId(),
				"OFFER_QUANTITY_UPDATED",
				"Updated offered quantity for '" + saved.getResourceName() + "' from "
					+ previousQty + " to " + reqQty + " " + saved.getUnit() + "."
			);
		}
		if (nonQuantityChanged || !quantityChanged) {
			auditService.recordEvent(
				verifiedPartner.getUser(),
				OfferValidationSupport.ENTITY_TYPE_OFFER,
				saved.getId(),
				"OFFER_UPDATED",
				"Updated resource offer #" + saved.getId() + " ('" + saved.getResourceName() + "')."
			);
		}

		List<AuditEventDTO> history = auditService.getEntityHistory(OfferValidationSupport.ENTITY_TYPE_OFFER, saved.getId());
		return OfferValidationSupport.toDetailsDTO(saved, reservedQty, deliveredQty, history, false);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResourceOfferDetailsDTO withdrawOffer(
			String partnerEmail,
			Long offerId,
			OfferWithdrawalRequest request) {
		PartnerOrganization org = loadOwnedOrganization(partnerEmail);
		ResourceOffer offer = resourceOfferRepo.findOwnedByIdForUpdate(offerId, org.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found with id: " + offerId));

		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Withdrawal reason is required.");
		}
		String reason = request.getReason().trim();

		if (offer.getStatus() == OfferStatus.WITHDRAWN
				|| offer.getStatus() == OfferStatus.EXPIRED
				|| offer.getStatus() == OfferStatus.EXHAUSTED) {
			throw new ConflictException(
				"Offers in status " + offer.getStatus().name() + " cannot be withdrawn."
			);
		}

		if (quantityAccountingService.hasActiveOfferCommitments(offer.getId())) {
			throw new ConflictException(
				"Cannot withdraw an offer with active allocations or dispatch commitments."
			);
		}

		offer.setStatus(OfferStatus.WITHDRAWN);
		offer.setWithdrawalReason(reason);
		offer.setWithdrawnAt(LocalDateTime.now());

		ResourceOffer saved = resourceOfferRepo.saveAndFlush(offer);
		auditService.recordEvent(
			org.getUser(),
			OfferValidationSupport.ENTITY_TYPE_OFFER,
			saved.getId(),
			"OFFER_WITHDRAWN",
			"Resource offer '" + saved.getResourceName() + "' withdrawn by partner. Reason: " + reason
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getArea()),
			NotificationType.OFFER_WITHDRAWN,
			NotificationSeverity.INFO,
			"Resource offer withdrawn",
			"Partner '" + org.getName() + "' withdrew offer '" + saved.getResourceName() + "'. Reason: " + reason,
			OfferValidationSupport.ENTITY_TYPE_OFFER,
			saved.getId(),
			"OFFER_WITHDRAWN:" + saved.getId()
		);

		QuantitySummaryDTO updatedSummary = quantityAccountingService.getOfferQuantitySummary(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(OfferValidationSupport.ENTITY_TYPE_OFFER, saved.getId());
		return OfferValidationSupport.toDetailsDTO(
			saved,
			updatedSummary.getActiveReservedQuantity(),
			updatedSummary.getVerifiedDeliveredQuantity(),
			history,
			false
		);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<OfferDTO> getCoordinatorOffers(
			String search,
			String category,
			String unit,
			String area,
			OfferStatus status,
			Long partnerId,
			LocalDateTime from,
			LocalDateTime to,
			boolean includeInactive,
			int page,
			int size,
			String sort) {
		validatePageAndDates(page, size, from, to);
		Sort sortOrder = parseSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;
		String normalizedUnit = (unit != null && !unit.isBlank())
			? NeedValidationSupport.validateUnit(unit).name()
			: null;

		Specification<ResourceOffer> spec = buildCoordinatorSpecification(
			search,
			normalizedCategory,
			normalizedUnit,
			area,
			status,
			partnerId,
			from,
			to,
			includeInactive
		);

		Page<ResourceOffer> resultPage = resourceOfferRepo.findAll(spec, pageable);
		List<OfferDTO> content = resultPage.getContent().stream()
			.map(offer -> {
				QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
				return OfferValidationSupport.toOfferDTO(
					offer,
					summary.getActiveReservedQuantity(),
					summary.getVerifiedDeliveredQuantity(),
					true
				);
			})
			.toList();

		return toPagedResponse(resultPage, content);
	}

	@Override
	@Transactional(readOnly = true)
	public ResourceOfferDetailsDTO getCoordinatorOfferById(Long offerId) {
		ResourceOffer offer = resourceOfferRepo.findDetailsById(offerId)
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found with id: " + offerId));

		QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
		List<AuditEventDTO> history = auditService.getEntityHistory(OfferValidationSupport.ENTITY_TYPE_OFFER, offer.getId());
		return OfferValidationSupport.toDetailsDTO(
			offer,
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			history,
			true
		);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isOfferEligibleForMatching(Long offerId) {
		return resourceOfferRepo.findDetailsById(offerId)
			.map(this::isEligibleNow)
			.orElse(false);
	}

	@Override
	@Transactional(readOnly = true)
	public ResourceOffer requireEligibleOffer(Long offerId) {
		ResourceOffer offer = resourceOfferRepo.findDetailsById(offerId)
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found with id: " + offerId));

		if (offer.getPartner().getVerificationStatus() != VerificationStatus.VERIFIED) {
			throw new ConflictException("Offer #" + offerId + " does not belong to a VERIFIED partner organization.");
		}
		if (offer.getStatus() != OfferStatus.AVAILABLE && offer.getStatus() != OfferStatus.PARTIALLY_ALLOCATED) {
			throw new ConflictException("Offer #" + offerId + " is not eligible for matching. Status: " + offer.getStatus().name() + ".");
		}
		LocalDateTime now = LocalDateTime.now();
		if (offer.getAvailableFrom() != null && offer.getAvailableFrom().isAfter(now)) {
			throw new ConflictException("Offer #" + offerId + " has not reached its availability start date yet.");
		}
		if (offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)) {
			throw new ConflictException("Offer #" + offerId + " has expired and is no longer eligible.");
		}
		QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
		if (summary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException("Offer #" + offerId + " has no remaining quantity available for allocation.");
		}
		return offer;
	}

	private boolean isEligibleNow(ResourceOffer offer) {
		if (offer.getPartner().getVerificationStatus() != VerificationStatus.VERIFIED) {
			return false;
		}
		if (offer.getStatus() != OfferStatus.AVAILABLE && offer.getStatus() != OfferStatus.PARTIALLY_ALLOCATED) {
			return false;
		}
		LocalDateTime now = LocalDateTime.now();
		if (offer.getAvailableFrom() != null && offer.getAvailableFrom().isAfter(now)) {
			return false;
		}
		if (offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)) {
			return false;
		}
		QuantitySummaryDTO summary = quantityAccountingService.getOfferQuantitySummary(offer);
		return summary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) > 0;
	}

	private PartnerOrganization loadOwnedOrganization(String partnerEmail) {
		String normalizedEmail = NeedValidationSupport.normalizeEmail(partnerEmail);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated partner user not found."));
		if (user.getRole() != Role.PARTNER) {
			throw new AccessDeniedException("Only users with the PARTNER role can manage resource offers.");
		}
		return partnerRepo.findByUserId(user.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet. Please register your organization first."
			));
	}

	private void validatePageAndDates(int page, int size, LocalDateTime from, LocalDateTime to) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
		if (from != null && to != null && from.isAfter(to)) {
			throw new BadRequestException("Start date 'from' cannot be after 'to'.");
		}
	}

	private Sort parseSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(Sort.Direction.DESC, "createdAt");
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed values: createdAt, availableUntil, resourceName, quantity."
			);
		}
		Sort.Direction direction = Sort.Direction.DESC;
		if (parts.length > 1) {
			String dir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(dir)) {
				direction = Sort.Direction.ASC;
			} else if ("DESC".equals(dir)) {
				direction = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction. Use 'asc' or 'desc'.");
			}
		}
		return Sort.by(direction, field);
	}

	private Specification<ResourceOffer> buildPartnerSpecification(
			Long partnerId,
			String search,
			String category,
			String unit,
			String area,
			OfferStatus status,
			LocalDateTime from,
			LocalDateTime to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("partner").get("id"), partnerId));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(root.get("resourceName")), pattern));
				try {
					searchOr.add(cb.equal(root.get("id"), Long.parseLong(trimmed)));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			addCommonFilters(root, predicates, cb, category, unit, area, status, from, to);
			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private Specification<ResourceOffer> buildCoordinatorSpecification(
			String search,
			String category,
			String unit,
			String area,
			OfferStatus status,
			Long partnerId,
			LocalDateTime from,
			LocalDateTime to,
			boolean includeInactive) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<ResourceOffer, PartnerOrganization> partnerJoin = root.join("partner");

			if (partnerId != null) {
				predicates.add(cb.equal(partnerJoin.get("id"), partnerId));
			}

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(root.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(partnerJoin.get("name")), pattern));
				try {
					searchOr.add(cb.equal(root.get("id"), Long.parseLong(trimmed)));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (!includeInactive && status == null) {
				LocalDateTime now = LocalDateTime.now();
				predicates.add(cb.equal(partnerJoin.get("verificationStatus"), VerificationStatus.VERIFIED));
				predicates.add(root.get("status").in(List.of(OfferStatus.AVAILABLE, OfferStatus.PARTIALLY_ALLOCATED)));
				predicates.add(cb.lessThanOrEqualTo(root.get("availableFrom"), now));
				predicates.add(cb.greaterThan(root.get("availableUntil"), now));

				Subquery<BigDecimal> committedSubquery = query.subquery(BigDecimal.class);
				Root<Allocation> allocRoot = committedSubquery.from(Allocation.class);
				committedSubquery.select(cb.coalesce(cb.sum(allocRoot.get("allocatedQty")), BigDecimal.ZERO));
				committedSubquery.where(
					cb.equal(allocRoot.get("offer"), root),
					cb.notEqual(allocRoot.get("status"), AllocationStatus.CANCELLED)
				);
				predicates.add(cb.greaterThan(root.get("quantity"), committedSubquery));
			}

			addCommonFilters(root, predicates, cb, category, unit, area, status, from, to);
			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private void addCommonFilters(
			Root<ResourceOffer> root,
			List<Predicate> predicates,
			jakarta.persistence.criteria.CriteriaBuilder cb,
			String category,
			String unit,
			String area,
			OfferStatus status,
			LocalDateTime from,
			LocalDateTime to) {
		if (category != null) {
			predicates.add(cb.equal(root.get("category"), category));
		}
		if (unit != null) {
			predicates.add(cb.equal(root.get("unit"), unit));
		}
		if (area != null && !area.isBlank()) {
			String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
			predicates.add(cb.like(cb.lower(root.get("area")), areaPattern));
		}
		if (status != null) {
			predicates.add(cb.equal(root.get("status"), status));
		}
		if (from != null) {
			predicates.add(cb.greaterThanOrEqualTo(root.get("availableUntil"), from));
		}
		if (to != null) {
			predicates.add(cb.lessThanOrEqualTo(root.get("availableFrom"), to));
		}
	}

	private <T> PagedResponse<T> toPagedResponse(Page<ResourceOffer> page, List<T> content) {
		return new PagedResponse<>(
			content,
			page.getNumber(),
			page.getSize(),
			page.getTotalElements(),
			page.getTotalPages(),
			page.isFirst(),
			page.isLast()
		);
	}
}
