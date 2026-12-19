package com.relieflink.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrackingPointDTO {

	private Long id;
	private Double latitude;
	private Double longitude;
	private Double accuracy;
	private Double speed;
	private Double heading;
	private LocalDateTime recordedAt;
	private LocalDateTime receivedAt;
	private Long sequenceNumber;
	private Double segmentDistanceMeters;
	private boolean flaggedImplausible;
}
