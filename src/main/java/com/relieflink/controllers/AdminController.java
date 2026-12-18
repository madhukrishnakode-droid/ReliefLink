package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.AdminCoordinatorDTO;
import com.relieflink.dto.AdminDashboardDTO;
import com.relieflink.dto.AdminUserDTO;
import com.relieflink.dto.AdminUserDetailsDTO;
import com.relieflink.dto.ApproveCoordinatorRequest;
import com.relieflink.dto.CreateCoordinatorRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.RejectCoordinatorRequest;
import com.relieflink.dto.UpdateCoordinatorAreasRequest;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.Role;
import com.relieflink.services.AdminDashboardService;
import com.relieflink.services.AdminUserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

	@Autowired
	private AdminDashboardService adminDashboardService;

	@Autowired
	private AdminUserService adminUserService;

	@GetMapping("/dashboard")
	public ResponseEntity<AdminDashboardDTO> getDashboard(Authentication authentication) {
		return ResponseEntity.ok(adminDashboardService.getDashboard(authentication.getName()));
	}

	@GetMapping("/users")
	public ResponseEntity<PagedResponse<AdminUserDTO>> getUsers(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) Role role,
			@RequestParam(required = false) Boolean active,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(adminUserService.getUsers(search, role, active, page, size, sort));
	}

	@GetMapping("/users/{id}")
	public ResponseEntity<AdminUserDetailsDTO> getUserById(@PathVariable Long id) {
		return ResponseEntity.ok(adminUserService.getUserById(id));
	}

	@PatchMapping("/users/{id}/activate")
	public ResponseEntity<AdminUserDetailsDTO> activateUser(
			@PathVariable Long id,
			Authentication authentication) {
		return ResponseEntity.ok(adminUserService.activateUser(id, authentication.getName()));
	}

	@PatchMapping("/users/{id}/deactivate")
	public ResponseEntity<AdminUserDetailsDTO> deactivateUser(
			@PathVariable Long id,
			Authentication authentication) {
		return ResponseEntity.ok(adminUserService.deactivateUser(id, authentication.getName()));
	}

	@GetMapping("/coordinators")
	public ResponseEntity<PagedResponse<AdminCoordinatorDTO>> getCoordinators(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) Boolean active,
			@RequestParam(defaultValue = "false") boolean unassignedOnly,
			@RequestParam(required = false) CoordinatorApprovalStatus approvalStatus,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			adminUserService.getCoordinators(search, area, active, unassignedOnly, approvalStatus, page, size, sort)
		);
	}

	@PostMapping("/coordinators")
	public ResponseEntity<AdminCoordinatorDTO> createCoordinator(
			Authentication authentication,
			@Valid @RequestBody CreateCoordinatorRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(adminUserService.createCoordinator(authentication.getName(), request));
	}

	@PatchMapping("/coordinators/{id}/approve")
	public ResponseEntity<AdminCoordinatorDTO> approveCoordinator(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody(required = false) ApproveCoordinatorRequest request) {
		return ResponseEntity.ok(
			adminUserService.approveCoordinator(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/coordinators/{id}/reject")
	public ResponseEntity<AdminCoordinatorDTO> rejectCoordinator(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody RejectCoordinatorRequest request) {
		return ResponseEntity.ok(
			adminUserService.rejectCoordinator(id, authentication.getName(), request)
		);
	}

	@PutMapping("/coordinators/{id}/areas")
	public ResponseEntity<AdminCoordinatorDTO> updateCoordinatorAreas(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody UpdateCoordinatorAreasRequest request) {
		return ResponseEntity.ok(
			adminUserService.updateCoordinatorAreas(id, authentication.getName(), request)
		);
	}
}
