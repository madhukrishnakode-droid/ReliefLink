package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportFilterDTO {

	private String from;
	private String to;
	private LocalDateTime fromBoundary;
	private LocalDateTime toBoundaryExclusiveOrInclusive;
	private boolean endBoundaryExclusive;
	private String category;
	private String area;
	private String status;
	private String verificationStatus;
	private String verificationMethod;
	private Long partnerId;
	private Long volunteerId;
	private String urgency;
	private String unit;
	private String mode;
	private String dateBasis;

	@JsonIgnore
	private List<String> scopedAreaKeys;
}
