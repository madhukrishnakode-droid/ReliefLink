package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.dto.NeedDTO;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.UrgencyLevel;

public interface AidNeedService {

	NeedDetailsDTO createNeed(String coordinatorEmail, NeedRequest request);

	default PagedResponse<NeedDTO> getNeeds(
		String search,
		String category,
		UrgencyLevel urgency,
		NeedStatus status,
		String area,
		LocalDateTime from,
		LocalDateTime to,
		int page,
		int size,
		String sort
	) {
		return getNeeds(search, category, urgency, status, area, from, to, false, page, size, sort);
	}

	PagedResponse<NeedDTO> getNeeds(
		String search,
		String category,
		UrgencyLevel urgency,
		NeedStatus status,
		String area,
		LocalDateTime from,
		LocalDateTime to,
		boolean activeOnly,
		int page,
		int size,
		String sort
	);

	NeedDetailsDTO getNeedById(Long id);

	NeedDetailsDTO updateNeed(Long id, String coordinatorEmail, NeedRequest request);
}
