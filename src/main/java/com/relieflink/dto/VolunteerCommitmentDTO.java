package com.relieflink.dto;

import java.time.LocalDateTime;

import com.relieflink.models.DispatchStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VolunteerCommitmentDTO {

	private Long dispatchId;
	private String resourceName;
	private String pickupArea;
	private String deliveryArea;
	private LocalDateTime plannedPickupAt;
	private LocalDateTime plannedDeliveryAt;
	private DispatchStatus status;
}
