package com.relieflink.services;

import java.time.LocalDate;

import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TaskDeclineRequest;
import com.relieflink.models.DispatchStatus;

public interface VolunteerTaskService {

	default PagedResponse<DispatchResponse> getMyTasks(
		String volunteerEmail,
		String search,
		DispatchStatus status,
		LocalDate plannedDate,
		Boolean overdue,
		int page,
		int size,
		String sort
	) {
		return getMyTasks(volunteerEmail, search, status, plannedDate, overdue, false, page, size, sort);
	}

	PagedResponse<DispatchResponse> getMyTasks(
		String volunteerEmail,
		String search,
		DispatchStatus status,
		LocalDate plannedDate,
		Boolean overdue,
		boolean upcoming,
		int page,
		int size,
		String sort
	);

	DispatchDetailsDTO getMyTaskById(String volunteerEmail, Long id);

	DispatchDetailsDTO acceptTask(String volunteerEmail, Long id);

	DispatchDetailsDTO declineTask(String volunteerEmail, Long id, TaskDeclineRequest request);
}
