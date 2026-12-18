package com.relieflink.controllers;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TaskDeclineRequest;
import com.relieflink.models.DispatchStatus;
import com.relieflink.services.VolunteerTaskService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/volunteer/tasks")
@PreAuthorize("hasRole('VOLUNTEER')")
public class VolunteerTaskController {

	@Autowired
	private VolunteerTaskService volunteerTaskService;

	@GetMapping
	public ResponseEntity<PagedResponse<DispatchResponse>> getMyTasks(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) DispatchStatus status,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate plannedDate,
			@RequestParam(required = false) Boolean overdue,
			@RequestParam(defaultValue = "false") boolean upcoming,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "priority") String sort) {
		return ResponseEntity.ok(
			volunteerTaskService.getMyTasks(
				authentication.getName(), search, status, plannedDate, overdue, upcoming, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<DispatchDetailsDTO> getMyTaskById(
			@PathVariable Long id,
			Authentication authentication) {
		return ResponseEntity.ok(volunteerTaskService.getMyTaskById(authentication.getName(), id));
	}

	@PatchMapping("/{id}/accept")
	public ResponseEntity<DispatchDetailsDTO> acceptTask(
			@PathVariable Long id,
			Authentication authentication) {
		return ResponseEntity.ok(volunteerTaskService.acceptTask(authentication.getName(), id));
	}

	@PatchMapping("/{id}/decline")
	public ResponseEntity<DispatchDetailsDTO> declineTask(
			@PathVariable Long id,
			@Valid @RequestBody TaskDeclineRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(volunteerTaskService.declineTask(authentication.getName(), id, request));
	}
}
