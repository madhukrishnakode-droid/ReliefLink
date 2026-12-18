package com.relieflink.services;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;

@Service
public class NotificationRecipientService {

	@Autowired
	private UserRepo userRepo;

	@Transactional(readOnly = true)
	public List<User> getAllAdmins() {
		return userRepo.findByRoleAndActiveTrueOrderByNameAsc(Role.ADMIN);
	}

	@Transactional(readOnly = true)
	public List<User> getAllCoordinators() {
		return userRepo.findByRoleAndActiveTrueOrderByNameAsc(Role.COORDINATOR).stream()
			.filter(User::isCoordinatorApproved)
			.toList();
	}

	@Transactional(readOnly = true)
	public List<User> getCoordinatorsForArea(String area) {
		if (area == null || area.isBlank()) {
			return List.of();
		}
		return userRepo.findByRoleAndActiveTrueOrderByNameAsc(Role.COORDINATOR).stream()
			.filter(User::isCoordinatorApproved)
			.filter(coordinator -> CoordinatorAreaSupport.hasAreaAccess(coordinator, area))
			.toList();
	}

	@Transactional(readOnly = true)
	public List<User> getAllVolunteers() {
		return userRepo.findByRoleAndActiveTrueOrderByNameAsc(Role.VOLUNTEER);
	}

	public Optional<User> resolvePartnerOwner(PartnerOrganization partner) {
		if (partner == null || partner.getUser() == null || partner.getUser().getId() == null) {
			return Optional.empty();
		}
		return Optional.of(partner.getUser());
	}

	public Optional<User> resolvePartnerOwner(ResourceOffer offer) {
		if (offer == null) {
			return Optional.empty();
		}
		return resolvePartnerOwner(offer.getPartner());
	}

	public Optional<User> resolveAssignedVolunteer(DispatchTask task) {
		if (task == null || task.getVolunteer() == null || task.getVolunteer().getId() == null) {
			return Optional.empty();
		}
		return Optional.of(task.getVolunteer());
	}
}
