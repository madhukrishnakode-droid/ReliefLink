package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.Role;
import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDetailsDTO {

	private Long id;
	private String name;
	private String email;
	private Role role;
	private boolean active;
	private List<String> assignedAreas;
	private CoordinatorApprovalStatus approvalStatus;
	private String preferredServiceArea;
	private String approvalRemarks;
	private LocalDateTime reviewedAt;
	private Long organizationId;
	private String organizationName;
	private VerificationStatus organizationVerificationStatus;
	private long activeAssignedTasksCount;
	private long activeAllocationsCount;
	private long needsCreatedCount;
	private long auditEventCount;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
