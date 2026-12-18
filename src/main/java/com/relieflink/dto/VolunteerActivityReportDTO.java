package com.relieflink.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VolunteerActivityReportDTO {

	private Long volunteerId;
	private String volunteerName;
	private long assignedTaskCount;
	private long acceptedTaskCount;
	private long declinedTaskCount;
	private long pickedUpTaskCount;
	private long physicallyDeliveredTaskCount;
	private long verifiedDeliveryCount;
	private long pendingVerificationCount;
	private long currentlyOverdueTaskCount;
	private long onTimeDeliveryCount;
	private long lateDeliveryCount;
	private BigDecimal onTimeDeliveryRate;
	private long historicalAcceptedEvents;
	private long historicalDeclinedEvents;
}
