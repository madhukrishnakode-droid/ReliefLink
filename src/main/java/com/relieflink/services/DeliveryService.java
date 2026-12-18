package com.relieflink.services;

import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryDiscrepancyRequest;
import com.relieflink.dto.DeliveryRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.PickupRequest;

public interface DeliveryService {

	DispatchDetailsDTO confirmPickup(Long taskId, String volunteerEmail, PickupRequest request);

	DispatchDetailsDTO recordDelivery(Long taskId, String volunteerEmail, DeliveryRequest request);

	DeliveryDetailsDTO reportDiscrepancy(
		Long taskId,
		String volunteerEmail,
		DeliveryDiscrepancyRequest request
	);
}
