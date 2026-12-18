package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.models.CoordinatorApprovalStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminCoordinatorDTO {

	private Long id;
	private String name;
	private String email;
	private boolean active;
	private CoordinatorApprovalStatus approvalStatus;
	private String preferredServiceArea;
	private String approvalRemarks;
	private LocalDateTime reviewedAt;
	private String reviewedByName;
	private List<String> assignedAreas;
	private long needsCreatedCount;
	private long activeNeedsCount;
	private long activeAllocationsCount;
	private long dispatchesCreatedCount;
	private LocalDateTime createdAt;
}
