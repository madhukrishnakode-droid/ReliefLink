package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.VolunteerSummaryDTO;
import com.relieflink.services.VolunteerManagementService;

@RestController
@RequestMapping("/api/coordinator/volunteers")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorVolunteerController {

	@Autowired
	private VolunteerManagementService volunteerManagementService;

	@GetMapping
	public ResponseEntity<PagedResponse<VolunteerSummaryDTO>> getVolunteers(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String workload,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "name,asc") String sort) {
		return ResponseEntity.ok(
			volunteerManagementService.getVolunteers(search, workload, page, size, sort)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<VolunteerSummaryDTO> getVolunteerById(@PathVariable Long id) {
		return ResponseEntity.ok(volunteerManagementService.getVolunteerSummaryById(id));
	}
}
