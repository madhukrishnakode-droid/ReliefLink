package com.relieflink.services;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.Role;
import com.relieflink.models.User;

@Service
public class TrackingAuthorizationServiceImpl implements TrackingAuthorizationService {

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	public boolean canViewDeliverySummary(User user, DispatchTask task) {
		return user != null && user.isActive() && task != null;
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canViewPreciseTracking(User user, DispatchTask task) {
		if (user == null || !user.isActive() || task == null || task.getAllocation() == null) {
			return false;
		}
		if (user.getRole() == Role.ADMIN) {
			return true;
		}
		if (user.getRole() == Role.COORDINATOR) {
			if (user.resolveCoordinatorApprovalStatus() != CoordinatorApprovalStatus.APPROVED) {
				return false;
			}
			String needArea = task.getAllocation().getNeed() != null
				? task.getAllocation().getNeed().getArea()
				: null;
			return needArea != null && CoordinatorAreaSupport.hasAreaAccess(user, needArea);
		}
		if (user.getRole() == Role.PARTNER) {
			PartnerOrganization partner = task.getAllocation().getOffer() != null
				? task.getAllocation().getOffer().getPartner()
				: null;
			return partner != null
				&& partner.getUser() != null
				&& partner.getUser().getId().equals(user.getId());
		}
		if (user.getRole() == Role.VOLUNTEER) {
			return task.getVolunteer() != null && task.getVolunteer().getId().equals(user.getId());
		}
		return false;
	}

	@Override
	@Transactional(readOnly = true)
	public void requirePreciseTrackingAccess(User user, DispatchTask task) {
		if (!canViewPreciseTracking(user, task)) {
			throw new AccessDeniedException(
				"You do not have permission to access precise tracking details for this delivery."
			);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public List<User> resolveAuthorizedLiveRecipients(DispatchTask task) {
		Map<Long, User> recipients = new LinkedHashMap<>();
		for (User admin : recipientService.getAllAdmins()) {
			if (admin.isActive()) {
				recipients.putIfAbsent(admin.getId(), admin);
			}
		}
		if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
			for (User coord : recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea())) {
				if (coord.isActive()) {
					recipients.putIfAbsent(coord.getId(), coord);
				}
			}
		}
		if (task.getAllocation() != null && task.getAllocation().getOffer() != null) {
			recipientService.resolvePartnerOwner(task.getAllocation().getOffer())
				.filter(User::isActive)
				.ifPresent(owner -> recipients.putIfAbsent(owner.getId(), owner));
		}
		if (task.getVolunteer() != null && task.getVolunteer().isActive()) {
			recipients.putIfAbsent(task.getVolunteer().getId(), task.getVolunteer());
		}
		return List.copyOf(recipients.values());
	}
}
