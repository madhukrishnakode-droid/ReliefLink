package com.relieflink.services;

import com.relieflink.dto.MatchingNeedDTO;
import com.relieflink.dto.MatchingOfferDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.UrgencyLevel;

public interface ResourceMatchingService {

	PagedResponse<MatchingNeedDTO> getEligibleNeeds(
		String coordinatorEmail,
		String search,
		String category,
		String area,
		UrgencyLevel urgency,
		String unit,
		int page,
		int size,
		String sort
	);

	PagedResponse<MatchingOfferDTO> getMatchingOffersForNeed(
		String coordinatorEmail,
		Long needId,
		String search,
		String area,
		boolean sameAreaOnly,
		int page,
		int size
	);
}
