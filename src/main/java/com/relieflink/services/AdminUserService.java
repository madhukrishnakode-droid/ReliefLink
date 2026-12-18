package com.relieflink.services;

import com.relieflink.dto.AdminCoordinatorDTO;
import com.relieflink.dto.AdminUserDTO;
import com.relieflink.dto.AdminUserDetailsDTO;
import com.relieflink.dto.ApproveCoordinatorRequest;
import com.relieflink.dto.CreateCoordinatorRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.RejectCoordinatorRequest;
import com.relieflink.dto.UpdateCoordinatorAreasRequest;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.Role;

public interface AdminUserService {

	PagedResponse<AdminUserDTO> getUsers(
		String search,
		Role role,
		Boolean active,
		int page,
		int size,
		String sort
	);

	AdminUserDetailsDTO getUserById(Long id);

	AdminUserDetailsDTO activateUser(Long id, String adminEmail);

	AdminUserDetailsDTO deactivateUser(Long id, String adminEmail);

	PagedResponse<AdminCoordinatorDTO> getCoordinators(
		String search,
		String area,
		Boolean active,
		boolean unassignedOnly,
		CoordinatorApprovalStatus approvalStatus,
		int page,
		int size,
		String sort
	);

	default PagedResponse<AdminCoordinatorDTO> getCoordinators(
			String search,
			String area,
			Boolean active,
			boolean unassignedOnly,
			int page,
			int size,
			String sort) {
		return getCoordinators(search, area, active, unassignedOnly, null, page, size, sort);
	}

	AdminCoordinatorDTO createCoordinator(String adminEmail, CreateCoordinatorRequest request);

	AdminCoordinatorDTO approveCoordinator(Long coordinatorId, String adminEmail, ApproveCoordinatorRequest request);

	AdminCoordinatorDTO rejectCoordinator(Long coordinatorId, String adminEmail, RejectCoordinatorRequest request);

	AdminCoordinatorDTO updateCoordinatorAreas(
		Long coordinatorId,
		String adminEmail,
		UpdateCoordinatorAreasRequest request
	);
}
