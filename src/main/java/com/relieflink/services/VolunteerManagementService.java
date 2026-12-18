package com.relieflink.services;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.VolunteerSummaryDTO;

public interface VolunteerManagementService {

	PagedResponse<VolunteerSummaryDTO> getVolunteers(
		String search,
		String workload,
		int page,
		int size,
		String sort
	);

	VolunteerSummaryDTO getVolunteerSummaryById(Long volunteerId);
}
