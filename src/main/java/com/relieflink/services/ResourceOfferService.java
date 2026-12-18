package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.dto.OfferDTO;
import com.relieflink.dto.OfferWithdrawalRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ResourceOfferDetailsDTO;
import com.relieflink.dto.ResourceOfferRequest;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;

public interface ResourceOfferService {

	ResourceOfferDetailsDTO createOffer(String partnerEmail, ResourceOfferRequest request);

	PagedResponse<OfferDTO> getMyOffers(
		String partnerEmail,
		String search,
		String category,
		String unit,
		String area,
		OfferStatus status,
		LocalDateTime from,
		LocalDateTime to,
		int page,
		int size,
		String sort
	);

	ResourceOfferDetailsDTO getMyOfferById(String partnerEmail, Long offerId);

	ResourceOfferDetailsDTO updateOffer(String partnerEmail, Long offerId, ResourceOfferRequest request);

	ResourceOfferDetailsDTO withdrawOffer(String partnerEmail, Long offerId, OfferWithdrawalRequest request);

	PagedResponse<OfferDTO> getCoordinatorOffers(
		String search,
		String category,
		String unit,
		String area,
		OfferStatus status,
		Long partnerId,
		LocalDateTime from,
		LocalDateTime to,
		boolean includeInactive,
		int page,
		int size,
		String sort
	);

	ResourceOfferDetailsDTO getCoordinatorOfferById(Long offerId);

	boolean isOfferEligibleForMatching(Long offerId);

	ResourceOffer requireEligibleOffer(Long offerId);
}
