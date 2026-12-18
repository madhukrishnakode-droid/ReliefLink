package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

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
	private List<String> assignedAreas;
	private long needsCreatedCount;
	private long activeNeedsCount;
	private long activeAllocationsCount;
	private long dispatchesCreatedCount;
	private LocalDateTime createdAt;
}
