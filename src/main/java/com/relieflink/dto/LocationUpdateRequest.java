package com.relieflink.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LocationUpdateRequest {

	@NotNull(message = "Latitude is required.")
	private Double latitude;

	@NotNull(message = "Longitude is required.")
	private Double longitude;

	@NotNull(message = "GPS accuracy is required.")
	private Double accuracy;

	private Double speed;

	private Double heading;

	@NotNull(message = "Device recorded timestamp is required.")
	private Instant recordedAt;

	@NotBlank(message = "Client event identifier is required.")
	@Size(max = 100, message = "Client event identifier must not exceed 100 characters.")
	private String clientEventId;

	private Long sequenceNumber;
}
