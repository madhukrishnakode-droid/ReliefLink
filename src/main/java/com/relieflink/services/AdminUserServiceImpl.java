package com.relieflink.services;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AdminCoordinatorDTO;
import com.relieflink.dto.AdminUserDTO;
import com.relieflink.dto.AdminUserDetailsDTO;
import com.relieflink.dto.ApproveCoordinatorRequest;
import com.relieflink.dto.CreateCoordinatorRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.RejectCoordinatorRequest;
import com.relieflink.dto.UpdateCoordinatorAreasRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Predicate;

@Service
public class AdminUserServiceImpl implements AdminUserService {

	private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;
	private static final int MAX_PAGE_SIZE = 100;
	private static final Set<String> ALLOWED_SORTS = Set.of("createdAt", "name", "email", "role", "id");
	private static final Set<NeedStatus> ACTIVE_NEED_STATUSES = Set.of(
		NeedStatus.PENDING,
		NeedStatus.OPEN,
		NeedStatus.PARTIALLY_ALLOCATED,
		NeedStatus.ALLOCATED,
		NeedStatus.PARTIALLY_FULFILLED
	);
	private static final Set<AllocationStatus> ACTIVE_ALLOCATION_STATUSES = Set.of(
		AllocationStatus.RESERVED,
		AllocationStatus.PROPOSED,
		AllocationStatus.CONFIRMED,
		AllocationStatus.DISPATCHED,
		AllocationStatus.DELIVERED
	);

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<AdminUserDTO> getUsers(
			String search,
			Role role,
			Boolean active,
			int page,
			int size,
			String sort) {
		validatePagination(page, size);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, ALLOWED_SORTS
		);
		Specification<User> spec = (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (search != null && !search.isBlank()) {
				String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(cb.coalesce(root.get("name"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(root.get("email"), "")), pattern)
				));
			}
			if (role != null) {
				predicates.add(cb.equal(root.get("role"), role));
			}
			if (active != null) {
				predicates.add(cb.equal(root.get("active"), active));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
		Sort springSort = Sort.by(sortSpec.direction(), sortSpec.field()).and(Sort.by(Sort.Direction.DESC, "id"));
		Page<User> result = userRepo.findAll(spec, PageRequest.of(page, size, springSort));
		List<AdminUserDTO> content = result.getContent().stream().map(this::toUserDTO).toList();
		return new PagedResponse<>(
			content,
			result.getNumber(),
			result.getSize(),
			result.getTotalElements(),
			result.getTotalPages(),
			result.isFirst(),
			result.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public AdminUserDetailsDTO getUserById(Long id) {
		User user = userRepo.findById(id)
			.orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
		return toUserDetailsDTO(user);
	}

	@Override
	@Transactional
	public AdminUserDetailsDTO activateUser(Long id, String adminEmail) {
		User admin = loadAdmin(adminEmail);
		User target = userRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
		if (target.isActive()) {
			return toUserDetailsDTO(target);
		}
		target.setActive(true);
		User saved = userRepo.saveAndFlush(target);
		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"USER_ACTIVATED",
			"Administrator activated " + saved.getRole().name() + " account '" + saved.getEmail() + "'."
		);
		notificationService.notifyUser(
			saved,
			NotificationType.USER_ACTIVATED,
			NotificationSeverity.SUCCESS,
			"Account activated",
			"Your ReliefLink account has been activated by an administrator.",
			"User",
			saved.getId(),
			"USER_ACTIVATED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toUserDetailsDTO(saved);
	}

	@Override
	@Transactional
	public AdminUserDetailsDTO deactivateUser(Long id, String adminEmail) {
		User admin = loadAdmin(adminEmail);
		User target = userRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
		if (Objects.equals(admin.getId(), target.getId())) {
			throw new ConflictException("You cannot deactivate your own active administrator account.");
		}
		if (!target.isActive()) {
			return toUserDetailsDTO(target);
		}
		if (target.getRole() == Role.ADMIN && userRepo.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
			throw new ConflictException("Cannot deactivate the last active Administrator account.");
		}
		if (target.getRole() == Role.VOLUNTEER) {
			long activeTasks = dispatchTaskRepo.countByVolunteerIdAndStatusIn(
				target.getId(), DispatchSupport.ACTIVE_DISPATCH_STATUSES
			);
			if (activeTasks > 0) {
				throw new ConflictException(
					"Volunteer has " + activeTasks
						+ " active dispatch task(s). Reassign or cancel active tasks before deactivating."
				);
			}
		} else if (target.getRole() == Role.PARTNER) {
			long activePartnerAllocs = allocationRepo.countByOfferPartnerUserIdAndStatusIn(
				target.getId(), ACTIVE_ALLOCATION_STATUSES
			);
			if (activePartnerAllocs > 0) {
				throw new ConflictException(
					"Partner organization has " + activePartnerAllocs
						+ " active allocation or delivery commitment(s). Resolve commitments before deactivating."
				);
			}
		}

		target.setActive(false);
		User saved = userRepo.saveAndFlush(target);
		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"USER_DEACTIVATED",
			"Administrator deactivated " + saved.getRole().name() + " account '" + saved.getEmail() + "'."
		);
		notificationService.notifyUsers(
			recipientService.getAllAdmins(),
			NotificationType.USER_DEACTIVATED,
			NotificationSeverity.WARNING,
			"User account deactivated",
			saved.getRole().name() + " account '" + saved.getName() + "' (" + saved.getEmail() + ") was deactivated.",
			"User",
			saved.getId(),
			"USER_DEACTIVATED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toUserDetailsDTO(saved);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<AdminCoordinatorDTO> getCoordinators(
			String search,
			String area,
			Boolean active,
			boolean unassignedOnly,
			CoordinatorApprovalStatus approvalStatus,
			int page,
			int size,
			String sort) {
		validatePagination(page, size);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, ALLOWED_SORTS
		);
		Sort springSort = Sort.by(sortSpec.direction(), sortSpec.field()).and(Sort.by(Sort.Direction.DESC, "id"));

		String normalizedAreaKey = CoordinatorAreaSupport.normalizeKey(area);
		String searchLower = search != null && !search.isBlank() ? search.trim().toLowerCase(Locale.ROOT) : null;

		List<User> allCoordinators = userRepo.findAll(
			(root, query, cb) -> cb.equal(root.get("role"), Role.COORDINATOR),
			springSort
		);
		List<AdminCoordinatorDTO> filtered = allCoordinators.stream()
			.filter(u -> active == null || u.isActive() == active)
			.filter(u -> approvalStatus == null || u.resolveCoordinatorApprovalStatus() == approvalStatus)
			.filter(u -> !unassignedOnly || u.getAssignedAreaList().isEmpty())
			.filter(u -> searchLower == null
				|| (u.getName() != null && u.getName().toLowerCase(Locale.ROOT).contains(searchLower))
				|| (u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).contains(searchLower))
				|| (u.getRequestedArea() != null && u.getRequestedArea().toLowerCase(Locale.ROOT).contains(searchLower))
				|| u.getAssignedAreaList().stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).contains(searchLower)))
			.filter(u -> normalizedAreaKey.isEmpty() || CoordinatorAreaSupport.hasAreaAccess(u, normalizedAreaKey))
			.map(this::toCoordinatorDTO)
			.toList();

		int total = filtered.size();
		int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
		int fromIndex = Math.min(page * size, total);
		int toIndex = Math.min(fromIndex + size, total);
		List<AdminCoordinatorDTO> slice = filtered.subList(fromIndex, toIndex);

		return new PagedResponse<>(
			slice,
			page,
			size,
			total,
			totalPages,
			page == 0,
			totalPages == 0 || page >= totalPages - 1
		);
	}

	@Override
	@Transactional
	public AdminCoordinatorDTO createCoordinator(String adminEmail, CreateCoordinatorRequest request) {
		User admin = loadAdmin(adminEmail);
		if (request == null) {
			throw new BadRequestException("Coordinator details are required.");
		}
		String normalizedEmail = DispatchSupport.normalizeEmail(request.getEmail());
		if (request.getPassword() == null
				|| request.getPassword().length() < 8
				|| request.getPassword().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
			throw new BadRequestException("Password must be between 8 and 72 bytes.");
		}
		if (userRepo.existsByEmail(normalizedEmail)) {
			throw new ConflictException("An account with this email already exists.");
		}

		List<String> areas = CoordinatorAreaSupport.normalizeAreaList(request.getAssignedAreas());

		User coordinator = new User();
		coordinator.setName(request.getName().trim());
		coordinator.setEmail(normalizedEmail);
		coordinator.setPasswordHash(passwordEncoder.encode(request.getPassword()));
		coordinator.setRole(Role.COORDINATOR);
		coordinator.setActive(true);
		coordinator.setApprovalStatus(CoordinatorApprovalStatus.APPROVED);
		coordinator.setReviewedById(admin.getId());
		coordinator.setReviewedByName(admin.getName());
		coordinator.setReviewedAt(LocalDateTime.now());
		coordinator.setAssignedAreaList(areas);

		User saved;
		try {
			saved = userRepo.saveAndFlush(coordinator);
		} catch (DataIntegrityViolationException ex) {
			throw new ConflictException("An account with this email already exists.");
		}

		String areaDesc = areas.isEmpty()
			? "no initial service areas assigned"
			: "assigned areas: " + String.join(", ", areas);
		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"COORDINATOR_CREATED",
			"Administrator provisioned Field Coordinator '" + saved.getName() + "' (" + saved.getEmail()
				+ ") with " + areaDesc + "."
		);

		notificationService.notifyUser(
			saved,
			NotificationType.COORDINATOR_CREATED,
			NotificationSeverity.INFO,
			"Field Coordinator account ready",
			areas.isEmpty()
				? "Your Field Coordinator account was created. An administrator will assign your service areas."
				: "Your Field Coordinator account was created for service area(s): " + String.join(", ", areas) + ".",
			"User",
			saved.getId(),
			"COORDINATOR_CREATED:" + saved.getId()
		);
		return toCoordinatorDTO(saved);
	}

	@Override
	@Transactional
	public AdminCoordinatorDTO approveCoordinator(
			Long coordinatorId,
			String adminEmail,
			ApproveCoordinatorRequest request) {
		User admin = loadAdmin(adminEmail);
		User target = userRepo.findByIdForUpdate(coordinatorId)
			.orElseThrow(() -> new ResourceNotFoundException("Coordinator not found with id: " + coordinatorId));
		if (target.getRole() != Role.COORDINATOR) {
			throw new BadRequestException("Only Field Coordinator registrations can be approved.");
		}
		if (target.resolveCoordinatorApprovalStatus() != CoordinatorApprovalStatus.PENDING) {
			throw new ConflictException("Only PENDING Field Coordinator registrations can be approved.");
		}

		List<String> initialAreas = request != null && request.getAssignedAreas() != null
			? CoordinatorAreaSupport.normalizeAreaList(request.getAssignedAreas())
			: List.of();
		String remarks = request != null && request.getRemarks() != null && !request.getRemarks().isBlank()
			? request.getRemarks().trim()
			: null;

		target.setApprovalStatus(CoordinatorApprovalStatus.APPROVED);
		target.setApprovalRemarks(remarks);
		target.setReviewedById(admin.getId());
		target.setReviewedByName(admin.getName());
		target.setReviewedAt(LocalDateTime.now());
		if (!initialAreas.isEmpty()) {
			target.setAssignedAreaList(initialAreas);
		}
		User saved = userRepo.saveAndFlush(target);

		String areaSummary = initialAreas.isEmpty()
			? "no authorized service areas assigned yet"
			: "authorized service areas [" + String.join(", ", initialAreas) + "]";
		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"COORDINATOR_APPROVED",
			"Administrator approved Field Coordinator registration for '" + saved.getName()
				+ "' (" + saved.getEmail() + ") with " + areaSummary + "."
		);

		notificationService.notifyUser(
			saved,
			NotificationType.COORDINATOR_APPROVED,
			NotificationSeverity.SUCCESS,
			"Field Coordinator account approved",
			initialAreas.isEmpty()
				? "Your Field Coordinator registration was approved. An administrator will assign your authorized service areas."
				: "Your Field Coordinator registration was approved for service area(s): "
					+ String.join(", ", initialAreas) + ".",
			"User",
			saved.getId(),
			"COORDINATOR_APPROVED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toCoordinatorDTO(saved);
	}

	@Override
	@Transactional
	public AdminCoordinatorDTO rejectCoordinator(
			Long coordinatorId,
			String adminEmail,
			RejectCoordinatorRequest request) {
		User admin = loadAdmin(adminEmail);
		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Rejection reason is required.");
		}
		User target = userRepo.findByIdForUpdate(coordinatorId)
			.orElseThrow(() -> new ResourceNotFoundException("Coordinator not found with id: " + coordinatorId));
		if (target.getRole() != Role.COORDINATOR) {
			throw new BadRequestException("Only Field Coordinator registrations can be rejected.");
		}
		if (target.resolveCoordinatorApprovalStatus() != CoordinatorApprovalStatus.PENDING) {
			throw new ConflictException("Only PENDING Field Coordinator registrations can be rejected.");
		}

		String reason = request.getReason().trim();
		target.setApprovalStatus(CoordinatorApprovalStatus.REJECTED);
		target.setApprovalRemarks(reason);
		target.setReviewedById(admin.getId());
		target.setReviewedByName(admin.getName());
		target.setReviewedAt(LocalDateTime.now());
		target.setAssignedAreaList(List.of());
		User saved = userRepo.saveAndFlush(target);

		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"COORDINATOR_REJECTED",
			"Administrator rejected Field Coordinator registration for '" + saved.getName()
				+ "' (" + saved.getEmail() + "). Reason: " + reason
		);

		notificationService.notifyUser(
			saved,
			NotificationType.COORDINATOR_REJECTED,
			NotificationSeverity.WARNING,
			"Field Coordinator registration rejected",
			"Your Field Coordinator application was rejected: " + reason
				+ " You can update your details and resubmit from your account status page.",
			"User",
			saved.getId(),
			"COORDINATOR_REJECTED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toCoordinatorDTO(saved);
	}

	@Override
	@Transactional
	public AdminCoordinatorDTO updateCoordinatorAreas(
			Long coordinatorId,
			String adminEmail,
			UpdateCoordinatorAreasRequest request) {
		User admin = loadAdmin(adminEmail);
		User target = userRepo.findByIdForUpdate(coordinatorId)
			.orElseThrow(() -> new ResourceNotFoundException("Coordinator not found with id: " + coordinatorId));
		if (target.getRole() != Role.COORDINATOR) {
			throw new BadRequestException("Service areas can only be assigned to Field Coordinator accounts.");
		}
		if (target.resolveCoordinatorApprovalStatus() != CoordinatorApprovalStatus.APPROVED) {
			throw new ConflictException(
				"Field Coordinator registration must be approved before authorized service areas can be assigned."
			);
		}
		List<String> previousAreas = target.getAssignedAreaList();
		List<String> nextAreas = CoordinatorAreaSupport.normalizeAreaList(
			request != null ? request.getAssignedAreas() : List.of()
		);
		target.setAssignedAreaList(nextAreas);
		User saved = userRepo.saveAndFlush(target);

		String prevLabel = previousAreas.isEmpty() ? "(none)" : String.join(", ", previousAreas);
		String nextLabel = nextAreas.isEmpty() ? "(none)" : String.join(", ", nextAreas);
		auditService.recordEvent(
			admin,
			"User",
			saved.getId(),
			"COORDINATOR_AREAS_UPDATED",
			"Updated service areas for Field Coordinator '" + saved.getName()
				+ "' from [" + prevLabel + "] to [" + nextLabel + "]."
		);
		notificationService.notifyUser(
			saved,
			NotificationType.COORDINATOR_AREAS_UPDATED,
			NotificationSeverity.INFO,
			"Authorized service areas updated",
			nextAreas.isEmpty()
				? "Your assigned service areas were cleared by an administrator."
				: "Your authorized service areas are now: " + nextLabel + ".",
			"User",
			saved.getId(),
			"COORDINATOR_AREAS_UPDATED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toCoordinatorDTO(saved);
	}

	private User loadAdmin(String adminEmail) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(adminEmail))
			.orElseThrow(() -> new AccessDeniedException("Authenticated administrator not found."));
		if (user.getRole() != Role.ADMIN) {
			throw new AccessDeniedException("Administrator privileges are required.");
		}
		return user;
	}

	private AdminUserDTO toUserDTO(User user) {
		PartnerOrganization org = user.getRole() == Role.PARTNER
			? partnerRepo.findByUserId(user.getId()).orElse(null)
			: null;
		return new AdminUserDTO(
			user.getId(),
			user.getName(),
			user.getEmail(),
			user.getRole(),
			user.isActive(),
			user.getAssignedAreaList(),
			user.resolveCoordinatorApprovalStatus(),
			user.getRequestedArea(),
			org != null ? org.getId() : null,
			org != null ? org.getName() : null,
			org != null ? org.getVerificationStatus() : null,
			user.getCreatedAt(),
			user.getUpdatedAt()
		);
	}

	private AdminUserDetailsDTO toUserDetailsDTO(User user) {
		PartnerOrganization org = user.getRole() == Role.PARTNER
			? partnerRepo.findByUserId(user.getId()).orElse(null)
			: null;
		long activeTasks = user.getRole() == Role.VOLUNTEER
			? dispatchTaskRepo.countByVolunteerIdAndStatusIn(user.getId(), DispatchSupport.ACTIVE_DISPATCH_STATUSES)
			: 0L;
		long activeAllocs = switch (user.getRole()) {
			case PARTNER -> allocationRepo.countByOfferPartnerUserIdAndStatusIn(user.getId(), ACTIVE_ALLOCATION_STATUSES);
			case COORDINATOR -> allocationRepo.countByCreatedByIdAndStatusIn(user.getId(), ACTIVE_ALLOCATION_STATUSES);
			default -> 0L;
		};
		long needsCount = user.getRole() == Role.COORDINATOR ? aidNeedRepo.countByCreatedById(user.getId()) : 0L;
		long auditsCount = auditEventRepo.countByActorId(user.getId());
		return new AdminUserDetailsDTO(
			user.getId(),
			user.getName(),
			user.getEmail(),
			user.getRole(),
			user.isActive(),
			user.getAssignedAreaList(),
			user.resolveCoordinatorApprovalStatus(),
			user.getRequestedArea(),
			user.getApprovalRemarks(),
			user.getReviewedAt(),
			org != null ? org.getId() : null,
			org != null ? org.getName() : null,
			org != null ? org.getVerificationStatus() : null,
			activeTasks,
			activeAllocs,
			needsCount,
			auditsCount,
			user.getCreatedAt(),
			user.getUpdatedAt()
		);
	}

	private AdminCoordinatorDTO toCoordinatorDTO(User coordinator) {
		long totalNeeds = aidNeedRepo.countByCreatedById(coordinator.getId());
		long activeNeeds = aidNeedRepo.countByCreatedByIdAndStatusIn(coordinator.getId(), ACTIVE_NEED_STATUSES);
		long activeAllocs = allocationRepo.countByCreatedByIdAndStatusIn(coordinator.getId(), ACTIVE_ALLOCATION_STATUSES);
		long dispatchesCreated = dispatchTaskRepo.countByAssignedById(coordinator.getId());
		String reviewedByName = coordinator.getReviewedByName();
		return new AdminCoordinatorDTO(
			coordinator.getId(),
			coordinator.getName(),
			coordinator.getEmail(),
			coordinator.isActive(),
			coordinator.resolveCoordinatorApprovalStatus(),
			coordinator.getRequestedArea(),
			coordinator.getApprovalRemarks(),
			coordinator.getReviewedAt(),
			reviewedByName,
			coordinator.getAssignedAreaList(),
			totalNeeds,
			activeNeeds,
			activeAllocs,
			dispatchesCreated,
			coordinator.getCreatedAt()
		);
	}

	private void validatePagination(int page, int size) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
	}
}
