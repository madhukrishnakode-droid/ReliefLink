package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.dto.DispatchCancellationRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchReassignmentRequest;
import com.relieflink.dto.DispatchReplanRequest;
import com.relieflink.dto.DispatchRequest;
import com.relieflink.dto.DispatchRescheduleRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.EligibleAllocationDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.UrgencyLevel;

public interface DispatchService {

	PagedResponse<EligibleAllocationDTO> getEligibleAllocationsForDispatch(
		String coordinatorEmail,
		String search,
		String category,
		UrgencyLevel urgency,
		String area,
		int page,
		int size,
		String sort
	);

	DispatchDetailsDTO createDispatch(String coordinatorEmail, DispatchRequest request);

	PagedResponse<DispatchResponse> getCoordinatorDispatches(
		String coordinatorEmail,
		String search,
		Long volunteerId,
		Long partnerId,
		String category,
		String area,
		DispatchStatus status,
		LocalDateTime from,
		LocalDateTime to,
		Boolean overdue,
		int page,
		int size,
		String sort
	);

	DispatchDetailsDTO getCoordinatorDispatchById(String coordinatorEmail, Long id);

	DispatchDetailsDTO reassignVolunteer(Long id, String coordinatorEmail, DispatchReassignmentRequest request);

	DispatchDetailsDTO rescheduleDispatch(Long id, String coordinatorEmail, DispatchRescheduleRequest request);

	DispatchDetailsDTO cancelDispatch(Long id, String coordinatorEmail, DispatchCancellationRequest request);

	DispatchDetailsDTO replanDispatch(Long id, String coordinatorEmail, DispatchReplanRequest request);

	boolean isTaskOverdue(DispatchTask task, LocalDateTime referenceTime);
}
