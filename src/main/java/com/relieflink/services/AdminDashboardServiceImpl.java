package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AdminCoordinatorDTO;
import com.relieflink.dto.AdminDashboardDTO;
import com.relieflink.dto.DashboardActivityDTO;
import com.relieflink.dto.DashboardAttentionDTO;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class AdminDashboardServiceImpl implements AdminDashboardService {

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private PartnerVerificationService partnerVerificationService;

	@Autowired
	private AdminUserService adminUserService;

	@Override
	@Transactional(readOnly = true)
	public AdminDashboardDTO getDashboard(String adminEmail) {
		User admin = userRepo.findByEmail(DispatchSupport.normalizeEmail(adminEmail))
			.orElseThrow(() -> new AccessDeniedException("Authenticated administrator not found."));
		if (admin.getRole() != Role.ADMIN) {
			throw new AccessDeniedException("Administrator privileges are required.");
		}

		LocalDateTime now = LocalDateTime.now();

		long totalUsers = userRepo.count();
		long activeUsers = userRepo.countByActiveTrue();
		long inactiveUsers = userRepo.countByActiveFalse();
		long totalCoordinators = userRepo.countByRole(Role.COORDINATOR);
		long activeCoordinators = userRepo.countByRoleAndActiveTrue(Role.COORDINATOR);
		long totalPartners = userRepo.countByRole(Role.PARTNER);
		long totalVolunteers = userRepo.countByRole(Role.VOLUNTEER);

		long pendingOrgs = 0;
		long verifiedOrgs = 0;
		long rejectedOrgs = 0;
		for (Object[] row : partnerRepo.countGroupedByVerificationStatus()) {
			VerificationStatus st = (VerificationStatus) row[0];
			long cnt = ((Number) row[1]).longValue();
			if (st == VerificationStatus.PENDING) pendingOrgs = cnt;
			else if (st == VerificationStatus.VERIFIED) verifiedOrgs = cnt;
			else if (st == VerificationStatus.REJECTED) rejectedOrgs = cnt;
		}
		long totalOrgs = pendingOrgs + verifiedOrgs + rejectedOrgs;

		long pendingCoords = adminUserService
			.getCoordinators(null, null, true, false, CoordinatorApprovalStatus.PENDING, 0, 1, "createdAt,desc")
			.getTotalElements();
		List<AdminCoordinatorDTO> unassignedCoords = adminUserService
			.getCoordinators(null, null, true, true, CoordinatorApprovalStatus.APPROVED, 0, 5, "createdAt,desc")
			.getContent();
		long unassignedCoordCount = adminUserService
			.getCoordinators(null, null, true, true, CoordinatorApprovalStatus.APPROVED, 0, 1, "createdAt,desc")
			.getTotalElements();

		long totalNeeds = 0;
		long openNeeds = 0;
		long fulfilledNeeds = 0;
		for (Object[] row : aidNeedRepo.countGroupedByStatus()) {
			NeedStatus st = (NeedStatus) row[0];
			long cnt = ((Number) row[1]).longValue();
			totalNeeds += cnt;
			if (st == NeedStatus.OPEN || st == NeedStatus.PARTIALLY_FULFILLED
					|| st == NeedStatus.PARTIALLY_ALLOCATED || st == NeedStatus.ALLOCATED) {
				openNeeds += cnt;
			} else if (st == NeedStatus.FULFILLED) {
				fulfilledNeeds += cnt;
			}
		}

		long totalOffers = 0;
		long availableOffers = 0;
		for (Object[] row : resourceOfferRepo.findDashboardOfferProjections()) {
			OfferStatus status = (OfferStatus) row[1];
			LocalDateTime availableFrom = (LocalDateTime) row[3];
			LocalDateTime availableUntil = (LocalDateTime) row[4];
			VerificationStatus partnerStatus = (VerificationStatus) row[5];
			totalOffers++;
			if (partnerStatus == VerificationStatus.VERIFIED
					&& (status == OfferStatus.AVAILABLE || status == OfferStatus.PARTIALLY_ALLOCATED)
					&& (availableFrom == null || !availableFrom.isAfter(now))
					&& (availableUntil != null && availableUntil.isAfter(now))) {
				availableOffers++;
			}
		}

		long activeAllocations = 0;
		for (Object[] row : allocationRepo.countGroupedByStatus()) {
			AllocationStatus st = (AllocationStatus) row[0];
			long cnt = ((Number) row[1]).longValue();
			if (st == AllocationStatus.RESERVED || st == AllocationStatus.PROPOSED
					|| st == AllocationStatus.CONFIRMED || st == AllocationStatus.DISPATCHED
					|| st == AllocationStatus.DELIVERED) {
				activeAllocations += cnt;
			}
		}

		long pendingDeliveries = 0;
		long verifiedDeliveries = 0;
		for (Object[] row : dispatchTaskRepo.findDashboardDeliveryVerificationProjections()) {
			com.relieflink.models.DispatchStatus dst = (com.relieflink.models.DispatchStatus) row[1];
			if (dst == com.relieflink.models.DispatchStatus.CONFIRMED) {
				verifiedDeliveries++;
			} else if (dst == com.relieflink.models.DispatchStatus.DELIVERED) {
				pendingDeliveries++;
			}
		}
		long overdueTasks = dispatchTaskRepo.countOverdueTasks(DispatchSupport.ACTIVE_DISPATCH_STATUSES, now);

		List<PartnerDetailsDTO> pendingOrgPreviews = partnerVerificationService
			.getOrganizations(null, null, null, VerificationStatus.PENDING, 0, 5, "createdAt,asc")
			.getContent();

		List<DashboardAttentionDTO> attention = new ArrayList<>();
		if (pendingCoords > 0) {
			attention.add(new DashboardAttentionDTO(
				"PENDING_COORDINATORS",
				"Pending Field Coordinator Applications",
				pendingCoords + " Field Coordinator registration(s) await administrator approval.",
				pendingCoords,
				"HIGH",
				"/admin/coordinators?tab=PENDING"
			));
		}
		if (pendingOrgs > 0) {
			attention.add(new DashboardAttentionDTO(
				"PENDING_PARTNERS",
				"Pending Partner Approvals",
				pendingOrgs + " organization application(s) await administrator verification.",
				pendingOrgs,
				"HIGH",
				"/admin/organizations"
			));
		}
		if (unassignedCoordCount > 0) {
			attention.add(new DashboardAttentionDTO(
				"UNASSIGNED_COORDINATORS",
				"Coordinators Without Service Areas",
				unassignedCoordCount + " active Field Coordinator(s) have no service areas assigned yet.",
				unassignedCoordCount,
				"MEDIUM",
				"/admin/coordinators"
			));
		}
		if (overdueTasks > 0 || pendingDeliveries > 0) {
			attention.add(new DashboardAttentionDTO(
				"SYSTEM_DELIVERIES",
				"Operational Oversight Snapshot",
				overdueTasks + " overdue distribution(s) and " + pendingDeliveries + " delivery verification(s) active across regions.",
				overdueTasks + pendingDeliveries,
				overdueTasks > 0 ? "CRITICAL" : "MEDIUM",
				"/admin/reports"
			));
		}

		List<DashboardActivityDTO> recentActivity = auditEventRepo.findRecentWithActor(PageRequest.of(0, 8))
			.stream()
			.map(this::toActivityDTO)
			.toList();

		return new AdminDashboardDTO(
			totalUsers,
			activeUsers,
			inactiveUsers,
			totalOrgs,
			pendingOrgs,
			verifiedOrgs,
			rejectedOrgs,
			totalCoordinators,
			pendingCoords,
			activeCoordinators,
			unassignedCoordCount,
			totalPartners,
			totalVolunteers,
			totalNeeds,
			openNeeds,
			fulfilledNeeds,
			totalOffers,
			availableOffers,
			activeAllocations,
			verifiedDeliveries,
			pendingDeliveries,
			overdueTasks,
			pendingOrgPreviews,
			unassignedCoords,
			attention,
			recentActivity,
			now
		);
	}

	private DashboardActivityDTO toActivityDTO(AuditEvent event) {
		String actorName = event.getActor() != null
			? event.getActor().getName()
			: (event.getActorNameAtEvent() != null ? event.getActorNameAtEvent() : "System Scheduler");
		String actorRole = event.getActorRoleAtEvent();
		if ((actorRole == null || actorRole.isBlank()) && event.getActor() != null) {
			actorRole = event.getActor().getRole().name();
		}
		return new DashboardActivityDTO(
			event.getEntityType(),
			event.getEntityId(),
			event.getAction(),
			event.getDescription(),
			actorName,
			event.getCreatedAt()
		);
	}
}
