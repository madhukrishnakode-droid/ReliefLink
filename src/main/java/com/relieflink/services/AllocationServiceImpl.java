package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

import com.relieflink.dto.AllocationCancellationRequest;
import com.relieflink.dto.AllocationDetailsDTO;
import com.relieflink.dto.AllocationRequest;
import com.relieflink.dto.AllocationResponse;
import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.exceptions.UnprocessableEntityException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

@Service
public class AllocationServiceImpl implements AllocationService {

	private static final String ENTITY_TYPE_ALLOCATION = "Allocation";
	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "allocatedQty", "status");

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AllocationResponse createAllocation(String coordinatorEmail, AllocationRequest request) {
		User coordinator = loadUserWithRole(
			coordinatorEmail,
			Role.COORDINATOR,
			"Only coordinators can create resource allocations."
		);

		if (request == null) {
			throw new BadRequestException("Allocation payload is required.");
		}
		if (request.getNeedId() == null) {
			throw new BadRequestException("Community need ID is required.");
		}
		if (request.getOfferId() == null) {
			throw new BadRequestException("Resource offer ID is required.");
		}
		if (request.getAllocatedQty() == null || request.getAllocatedQty().compareTo(BigDecimal.ZERO) <= 0) {
			throw new BadRequestException("Allocated quantity must be greater than zero.");
		}

		String requestId = (request.getRequestId() != null && !request.getRequestId().isBlank())
			? request.getRequestId().trim()
			: null;

		if (requestId != null) {
			Allocation existing = allocationRepo.findByRequestId(requestId).orElse(null);
			if (existing != null) {
				if (existing.getNeed().getId().equals(request.getNeedId())
						&& existing.getOffer().getId().equals(request.getOfferId())
						&& existing.getAllocatedQty().compareTo(request.getAllocatedQty()) == 0) {
					return toAllocationResponse(existing, false);
				}
				throw new ConflictException(
					"Duplicate requestId '" + requestId + "' conflicts with an existing allocation."
				);
			}
		}

		// Consistent pessimistic write lock ordering: always AidNeed before ResourceOffer.
		AidNeed need = aidNeedRepo.findByIdForUpdate(request.getNeedId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Community need not found with id: " + request.getNeedId()
			));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "allocate resources for this area");

		ResourceOffer offer = resourceOfferRepo.findByIdForUpdate(request.getOfferId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Resource offer not found with id: " + request.getOfferId()
			));

		LocalDateTime now = LocalDateTime.now();
		validateNeedEligibleForAllocation(need, now);
		validateOfferEligibleForAllocation(offer, now);
		validateCompatibility(need, offer);

		MeasurementUnit unit = NeedValidationSupport.validateUnit(need.getUnit());
		BigDecimal requestedQty = NeedValidationSupport.validateQuantity(request.getAllocatedQty(), unit);

		QuantitySummaryDTO needSummary = quantityAccountingService.getNeedQuantitySummary(need);
		QuantitySummaryDTO offerSummary = quantityAccountingService.getOfferQuantitySummary(offer);

		if (needSummary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException(
				"Community need #" + need.getId() + " has no remaining allocatable quantity."
			);
		}
		if (offerSummary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " has no remaining allocatable quantity."
			);
		}
		if (requestedQty.compareTo(offerSummary.getRemainingAllocatableQuantity()) > 0) {
			throw new ConflictException(
				"Allocated quantity (" + requestedQty + " " + offer.getUnit()
				+ ") exceeds remaining available offer quantity ("
				+ offerSummary.getRemainingAllocatableQuantity() + " " + offer.getUnit() + ")."
			);
		}
		if (requestedQty.compareTo(needSummary.getRemainingAllocatableQuantity()) > 0) {
			throw new ConflictException(
				"Allocated quantity (" + requestedQty + " " + need.getUnit()
				+ ") exceeds remaining allocatable need quantity ("
				+ needSummary.getRemainingAllocatableQuantity() + " " + need.getUnit() + ")."
			);
		}

		Allocation allocation = new Allocation();
		allocation.setNeed(need);
		allocation.setOffer(offer);
		allocation.setAllocatedQty(requestedQty);
		allocation.setCreatedBy(coordinator);
		allocation.setStatus(AllocationStatus.RESERVED);
		allocation.setRequestId(requestId);

		Allocation saved = allocationRepo.saveAndFlush(allocation);

		BigDecimal remainingOfferAfter = offerSummary.getRemainingAllocatableQuantity().subtract(requestedQty);
		if (remainingOfferAfter.compareTo(BigDecimal.ZERO) == 0) {
			offer.setStatus(OfferStatus.EXHAUSTED);
		} else {
			offer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);
		}
		resourceOfferRepo.saveAndFlush(offer);

		auditService.recordEvent(
			coordinator,
			ENTITY_TYPE_ALLOCATION,
			saved.getId(),
			"ALLOCATION_CREATED",
			"Reserved " + saved.getAllocatedQty() + " " + offer.getUnit() + " from Offer #" + offer.getId()
				+ " ('" + offer.getResourceName() + "') for Need #" + need.getId()
				+ " (" + need.getArea() + "). Offer status: " + offer.getStatus().name() + "."
		);
		recipientService.resolvePartnerOwner(offer).ifPresent(owner -> {
			notificationService.notifyUser(
				owner,
				NotificationType.ALLOCATION_CREATED,
				NotificationSeverity.INFO,
				"New resource allocation created",
				saved.getAllocatedQty() + " " + offer.getUnit() + " reserved from your offer '"
					+ offer.getResourceName() + "' for Need #" + need.getId() + " (" + need.getArea() + ").",
				ENTITY_TYPE_ALLOCATION,
				saved.getId(),
				"ALLOCATION_CREATED:" + saved.getId()
			);
			if (offer.getStatus() == OfferStatus.EXHAUSTED) {
				notificationService.notifyUser(
					owner,
					NotificationType.OFFER_EXHAUSTED,
					NotificationSeverity.INFO,
					"Resource offer fully allocated",
					"Your resource offer #" + offer.getId() + " ('" + offer.getResourceName()
						+ "') has no remaining available quantity.",
					OfferValidationSupport.ENTITY_TYPE_OFFER,
					offer.getId(),
					"OFFER_EXHAUSTED:" + offer.getId() + ":" + saved.getId()
				);
			}
		});

		return toAllocationResponse(saved, false);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<AllocationResponse> getCoordinatorAllocations(
			String coordinatorEmail,
			String search,
			AllocationStatus status,
			String category,
			String area,
			Long needId,
			Long offerId,
			LocalDateTime from,
			LocalDateTime to,
			boolean activeOnly,
			int page,
			int size,
			String sort) {
		User coordinator = loadUserWithRole(
			coordinatorEmail,
			Role.COORDINATOR,
			"Only coordinators can view coordinator allocations."
		);
		validatePageAndDates(page, size, from, to);
		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}
		Sort sortOrder = parseSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		Specification<Allocation> spec = buildAllocationSpecification(
			null,
			assignedAreaKeys,
			search,
			status,
			activeOnly,
			normalizedCategory,
			area,
			needId,
			offerId,
			from,
			to
		);

		Page<Allocation> resultPage = allocationRepo.findAll(spec, pageable);
		List<AllocationResponse> content = resultPage.getContent().stream()
			.map(allocation -> toAllocationResponse(allocation, false))
			.toList();

		return toPagedResponse(resultPage, content);
	}

	@Override
	@Transactional(readOnly = true)
	public AllocationDetailsDTO getCoordinatorAllocationById(String coordinatorEmail, Long id) {
		User coordinator = loadUserWithRole(
			coordinatorEmail,
			Role.COORDINATOR,
			"Only coordinators can view allocation details."
		);
		Allocation allocation = allocationRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, allocation.getNeed().getArea(), "view allocation details");
		return toDetailsDTO(allocation, false);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AllocationDetailsDTO cancelAllocation(
			Long id,
			String coordinatorEmail,
			AllocationCancellationRequest request) {
		User coordinator = loadUserWithRole(
			coordinatorEmail,
			Role.COORDINATOR,
			"Only coordinators can cancel resource allocations."
		);

		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Cancellation reason is required.");
		}
		String reason = request.getReason().trim();

		Allocation ref = allocationRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + id));

		// Lock AidNeed then ResourceOffer in the exact same order as createAllocation before locking Allocation.
		AidNeed need = aidNeedRepo.findByIdForUpdate(ref.getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found for allocation #" + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "cancel allocations in this area");
		ResourceOffer offer = resourceOfferRepo.findByIdForUpdate(ref.getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found for allocation #" + id));
		Allocation allocation = allocationRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + id));

		if (allocation.getStatus() == AllocationStatus.CANCELLED) {
			throw new ConflictException("Allocation #" + id + " is already cancelled.");
		}
		if (allocation.getStatus() == AllocationStatus.FULFILLED
				|| allocation.getStatus() == AllocationStatus.DELIVERED) {
			throw new ConflictException(
				"Allocation #" + id + " cannot be cancelled because delivery is already in status "
				+ allocation.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.RESERVED && allocation.getStatus() != AllocationStatus.PROPOSED) {
			throw new ConflictException(
				"Only RESERVED allocations without active dispatch can be cancelled. Current status: "
				+ allocation.getStatus().name() + "."
			);
		}
		if (allocation.getDispatchTask() != null
				&& allocation.getDispatchTask().getStatus() != DispatchStatus.CANCELLED) {
			throw new ConflictException(
				"Allocation #" + id + " already has an active dispatch task and cannot be cancelled here."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		allocation.setStatus(AllocationStatus.CANCELLED);
		allocation.setCancelledBy(coordinator);
		allocation.setCancelledAt(now);
		allocation.setCancellationReason(reason);
		Allocation saved = allocationRepo.saveAndFlush(allocation);

		OfferStatus previousOfferStatus = offer.getStatus();
		QuantitySummaryDTO updatedOfferSummary = quantityAccountingService.getOfferQuantitySummary(offer);

		if (previousOfferStatus == OfferStatus.EXHAUSTED || previousOfferStatus == OfferStatus.PARTIALLY_ALLOCATED) {
			if (offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)) {
				offer.setStatus(OfferStatus.EXPIRED);
			} else if (offer.getPartner().getVerificationStatus() == VerificationStatus.VERIFIED
					&& updatedOfferSummary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) > 0) {
				if (updatedOfferSummary.getActiveReservedQuantity().compareTo(BigDecimal.ZERO) == 0) {
					offer.setStatus(OfferStatus.AVAILABLE);
				} else {
					offer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);
				}
			}
			resourceOfferRepo.saveAndFlush(offer);
		}

		auditService.recordEvent(
			coordinator,
			ENTITY_TYPE_ALLOCATION,
			saved.getId(),
			"ALLOCATION_CANCELLED",
			"Cancelled allocation #" + saved.getId() + " (" + saved.getAllocatedQty() + " " + offer.getUnit()
				+ " for Need #" + need.getId() + "). Reason: " + reason
		);
		auditService.recordEvent(
			coordinator,
			ENTITY_TYPE_ALLOCATION,
			saved.getId(),
			"RESERVATION_RELEASED",
			"Released " + saved.getAllocatedQty() + " " + offer.getUnit() + " back to Offer #" + offer.getId()
				+ " (status: " + previousOfferStatus.name() + " -> " + offer.getStatus().name() + ")."
		);
		recipientService.resolvePartnerOwner(offer).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.ALLOCATION_CANCELLED,
				NotificationSeverity.INFO,
				"Resource allocation cancelled",
				"Allocation #" + saved.getId() + " (" + saved.getAllocatedQty() + " " + offer.getUnit()
					+ " from '" + offer.getResourceName() + "') was cancelled and its reservation released.",
				ENTITY_TYPE_ALLOCATION,
				saved.getId(),
				"ALLOCATION_CANCELLED:" + saved.getId()
			)
		);

		Allocation refreshed = allocationRepo.findDetailsById(saved.getId()).orElse(saved);
		return toDetailsDTO(refreshed, false);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<AllocationResponse> getPartnerAllocations(
			String partnerEmail,
			String search,
			AllocationStatus status,
			String category,
			Long offerId,
			boolean activeOnly,
			int page,
			int size,
			String sort) {
		PartnerOrganization org = loadOwnedOrganization(partnerEmail);
		validatePageAndDates(page, size, null, null);
		Sort sortOrder = parseSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		Specification<Allocation> spec = buildAllocationSpecification(
			org.getId(),
			null,
			search,
			status,
			activeOnly,
			normalizedCategory,
			null,
			null,
			offerId,
			null,
			null
		);

		Page<Allocation> resultPage = allocationRepo.findAll(spec, pageable);
		List<AllocationResponse> content = resultPage.getContent().stream()
			.map(allocation -> toAllocationResponse(allocation, true))
			.toList();

		return toPagedResponse(resultPage, content);
	}

	@Override
	@Transactional(readOnly = true)
	public AllocationDetailsDTO getPartnerAllocationById(String partnerEmail, Long id) {
		PartnerOrganization org = loadOwnedOrganization(partnerEmail);
		Allocation allocation = allocationRepo.findOwnedDetailsById(id, org.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + id));
		return toDetailsDTO(allocation, true);
	}

	private void validateNeedEligibleForAllocation(AidNeed need, LocalDateTime now) {
		if (need.getStatus() != NeedStatus.OPEN && need.getStatus() != NeedStatus.PARTIALLY_FULFILLED) {
			throw new ConflictException(
				"Community need #" + need.getId() + " is not eligible for allocation. Status: " + need.getStatus().name() + "."
			);
		}
		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(now)) {
			throw new ConflictException(
				"Community need #" + need.getId() + " has expired and cannot receive new allocations."
			);
		}
	}

	private void validateOfferEligibleForAllocation(ResourceOffer offer, LocalDateTime now) {
		if (offer.getPartner() == null || offer.getPartner().getVerificationStatus() != VerificationStatus.VERIFIED) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " does not belong to a VERIFIED partner organization."
			);
		}
		if (offer.getStatus() != OfferStatus.AVAILABLE && offer.getStatus() != OfferStatus.PARTIALLY_ALLOCATED) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " is not eligible for allocation. Status: " + offer.getStatus().name() + "."
			);
		}
		if (offer.getAvailableFrom() != null && offer.getAvailableFrom().isAfter(now)) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " is not yet within its availability window."
			);
		}
		if (offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " has expired and cannot be allocated."
			);
		}
	}

	private void validateCompatibility(AidNeed need, ResourceOffer offer) {
		if (!need.getCategory().equalsIgnoreCase(offer.getCategory())) {
			throw new UnprocessableEntityException(
				"Resource category mismatch: Need #" + need.getId() + " requires " + need.getCategory()
				+ " whereas Offer #" + offer.getId() + " provides " + offer.getCategory() + "."
			);
		}
		if (!need.getUnit().equalsIgnoreCase(offer.getUnit())) {
			throw new UnprocessableEntityException(
				"Measurement unit mismatch: Need #" + need.getId() + " requires " + need.getUnit()
				+ " whereas Offer #" + offer.getId() + " uses " + offer.getUnit()
				+ ". Unit conversion is not permitted."
			);
		}
	}

	private AllocationResponse toAllocationResponse(Allocation allocation, boolean partnerView) {
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		DispatchTask dispatchTask = allocation.getDispatchTask();
		User creator = allocation.getCreatedBy();

		boolean crossArea = !normalizeArea(need.getArea()).equals(normalizeArea(offer.getArea()));

		var proof = dispatchTask != null ? dispatchTask.getDeliveryProof() : null;
		return new AllocationResponse(
			allocation.getId(),
			need.getId(),
			need.getCategory(),
			need.getUrgency(),
			need.getArea(),
			need.getStatus(),
			need.getHouseholdSizeBand(),
			need.getValidUntil(),
			offer.getId(),
			offer.getResourceName(),
			offer.getCategory(),
			offer.getArea(),
			offer.getStatus(),
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			allocation.getAllocatedQty(),
			need.getUnit(),
			allocation.getStatus(),
			crossArea,
			dispatchTask != null,
			dispatchTask != null ? dispatchTask.getId() : null,
			dispatchTask != null ? dispatchTask.getStatus().name() : null,
			dispatchTask != null ? dispatchTask.getPlannedPickupAt() : null,
			proof != null ? proof.getVerificationStatus() : null,
			partnerView ? null : allocation.getRequestId(),
			partnerView ? null : (creator != null ? creator.getName() : null),
			partnerView ? null : (creator != null ? creator.getEmail() : null),
			allocation.getCancellationReason(),
			allocation.getCancelledAt(),
			allocation.getCreatedAt(),
			allocation.getUpdatedAt()
		);
	}

	private AllocationDetailsDTO toDetailsDTO(Allocation allocation, boolean partnerView) {
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		DispatchTask dispatchTask = allocation.getDispatchTask();
		User creator = allocation.getCreatedBy();
		User canceller = allocation.getCancelledBy();

		QuantitySummaryDTO needQuantities = quantityAccountingService.getNeedQuantitySummary(need);
		QuantitySummaryDTO offerQuantities = quantityAccountingService.getOfferQuantitySummary(offer);
		List<AuditEventDTO> history = auditService.getEntityHistory(ENTITY_TYPE_ALLOCATION, allocation.getId());

		boolean crossArea = !normalizeArea(need.getArea()).equals(normalizeArea(offer.getArea()));

		var proof = dispatchTask != null ? dispatchTask.getDeliveryProof() : null;
		return new AllocationDetailsDTO(
			allocation.getId(),
			allocation.getAllocatedQty(),
			need.getUnit(),
			allocation.getStatus(),
			crossArea,
			partnerView ? null : allocation.getRequestId(),
			need.getId(),
			need.getCategory(),
			need.getUrgency(),
			need.getArea(),
			need.getHouseholdSizeBand(),
			need.getDescription(),
			need.getValidUntil(),
			need.getStatus(),
			needQuantities,
			offer.getId(),
			offer.getResourceName(),
			offer.getCategory(),
			offer.getArea(),
			offer.getDescription(),
			offer.getAvailableFrom(),
			offer.getAvailableUntil(),
			offer.getStatus(),
			offerQuantities,
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			partner != null ? partner.getVerificationStatus() : null,
			partner != null ? partner.getContactPerson() : null,
			partner != null ? partner.getContactNumber() : null,
			dispatchTask != null,
			dispatchTask != null ? dispatchTask.getId() : null,
			dispatchTask != null ? dispatchTask.getStatus().name() : null,
			dispatchTask != null ? dispatchTask.getPlannedPickupAt() : null,
			dispatchTask != null ? (dispatchTask.getPlannedDeliveryAt() != null ? dispatchTask.getPlannedDeliveryAt() : dispatchTask.getPlannedAt()) : null,
			dispatchTask != null ? dispatchTask.getPickedUpAt() : null,
			dispatchTask != null ? dispatchTask.getDeliveredAt() : null,
			proof != null && proof.getVerificationStatus() != null ? proof.getVerificationStatus().name() : null,
			proof != null ? proof.getConfirmedAt() : null,
			dispatchTask != null ? dispatchTask.getRemarks() : null,
			partnerView ? null : (creator != null ? creator.getId() : null),
			partnerView ? null : (creator != null ? creator.getName() : null),
			partnerView ? null : (creator != null ? creator.getEmail() : null),
			partnerView ? null : (canceller != null ? canceller.getId() : null),
			partnerView ? null : (canceller != null ? canceller.getName() : null),
			allocation.getCancelledAt(),
			allocation.getCancellationReason(),
			allocation.getCreatedAt(),
			allocation.getUpdatedAt(),
			history
		);
	}

	private Specification<Allocation> buildAllocationSpecification(
			Long partnerIdScope,
			List<String> coordinatorAreaKeys,
			String search,
			AllocationStatus status,
			boolean activeOnly,
			String category,
			String area,
			Long needId,
			Long offerId,
			LocalDateTime from,
			LocalDateTime to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<Allocation, AidNeed> needJoin = root.join("need");
			Join<Allocation, ResourceOffer> offerJoin = root.join("offer");
			Join<ResourceOffer, PartnerOrganization> partnerJoin = offerJoin.join("partner");

			if (partnerIdScope != null) {
				predicates.add(cb.equal(partnerJoin.get("id"), partnerIdScope));
			}
			if (coordinatorAreaKeys != null) {
				predicates.add(cb.lower(cb.trim(needJoin.get("area"))).in(coordinatorAreaKeys));
			}

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(needJoin.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(offerJoin.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(partnerJoin.get("name")), pattern));
				try {
					Long parsedId = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsedId));
					searchOr.add(cb.equal(needJoin.get("id"), parsedId));
					searchOr.add(cb.equal(offerJoin.get("id"), parsedId));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			} else if (activeOnly) {
				predicates.add(root.get("status").in(
					AllocationStatus.RESERVED,
					AllocationStatus.PROPOSED,
					AllocationStatus.CONFIRMED,
					AllocationStatus.DISPATCHED,
					AllocationStatus.DELIVERED
				));
			}
			if (category != null) {
				predicates.add(cb.equal(needJoin.get("category"), category));
			}
			if (area != null && !area.isBlank()) {
				String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(needJoin.get("area")), areaPattern),
					cb.like(cb.lower(offerJoin.get("area")), areaPattern)
				));
			}
			if (needId != null) {
				predicates.add(cb.equal(needJoin.get("id"), needId));
			}
			if (offerId != null) {
				predicates.add(cb.equal(offerJoin.get("id"), offerId));
			}
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private PartnerOrganization loadOwnedOrganization(String partnerEmail) {
		User user = loadUserWithRole(
			partnerEmail,
			Role.PARTNER,
			"Only partner users can view organization allocations."
		);
		return partnerRepo.findByUserId(user.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet. Please register your organization first."
			));
	}

	private User loadUserWithRole(String email, Role expectedRole, String deniedMessage) {
		String normalizedEmail = NeedValidationSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
		if (user.getRole() != expectedRole) {
			throw new AccessDeniedException(deniedMessage);
		}
		return user;
	}

	private String normalizeArea(String area) {
		return area != null ? area.trim().toLowerCase(Locale.ROOT) : "";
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
				"Invalid sort field '" + field + "'. Allowed fields: createdAt, allocatedQty, status."
			);
		}
		Sort.Direction direction = Sort.Direction.DESC;
		if (parts.length > 1 && !parts[1].isBlank()) {
			String dir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(dir)) {
				direction = Sort.Direction.ASC;
			} else if (!"DESC".equals(dir)) {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed values: asc, desc.");
			}
		}
		return Sort.by(direction, field);
	}

	private PagedResponse<AllocationResponse> toPagedResponse(
			Page<Allocation> resultPage,
			List<AllocationResponse> content) {
		return new PagedResponse<>(
			content,
			resultPage.getNumber(),
			resultPage.getSize(),
			resultPage.getTotalElements(),
			resultPage.getTotalPages(),
			resultPage.isFirst(),
			resultPage.isLast()
		);
	}
}
