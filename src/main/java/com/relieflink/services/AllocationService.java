package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.dto.AllocationCancellationRequest;
import com.relieflink.dto.AllocationDetailsDTO;
import com.relieflink.dto.AllocationRequest;
import com.relieflink.dto.AllocationResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.AllocationStatus;

public interface AllocationService {

	AllocationResponse createAllocation(String coordinatorEmail, AllocationRequest request);

	default PagedResponse<AllocationResponse> getCoordinatorAllocations(
		String search,
		AllocationStatus status,
		String category,
		String area,
		Long needId,
		Long offerId,
		LocalDateTime from,
		LocalDateTime to,
		int page,
		int size,
		String sort
	) {
		return getCoordinatorAllocations(search, status, category, area, needId, offerId, from, to, false, page, size, sort);
	}

	PagedResponse<AllocationResponse> getCoordinatorAllocations(
		String search,
		AllocationStatus status,
		String category,
		String area,
		Long needId,
		Long offerId,
		LocalDateTime from,
		LocalDateTime to,
		boolean activeOnly,
		int page,
		int size,
		String sort
	);

	AllocationDetailsDTO getCoordinatorAllocationById(Long id);

	AllocationDetailsDTO cancelAllocation(Long id, String coordinatorEmail, AllocationCancellationRequest request);

	default PagedResponse<AllocationResponse> getPartnerAllocations(
		String partnerEmail,
		String search,
		AllocationStatus status,
		String category,
		Long offerId,
		int page,
		int size,
		String sort
	) {
		return getPartnerAllocations(partnerEmail, search, status, category, offerId, false, page, size, sort);
	}

	PagedResponse<AllocationResponse> getPartnerAllocations(
		String partnerEmail,
		String search,
		AllocationStatus status,
		String category,
		Long offerId,
		boolean activeOnly,
		int page,
		int size,
		String sort
	);

	AllocationDetailsDTO getPartnerAllocationById(String partnerEmail, Long id);
}
