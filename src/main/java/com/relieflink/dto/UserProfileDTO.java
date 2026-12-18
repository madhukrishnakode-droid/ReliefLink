package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.Role;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDTO {

	private Long id;
	private String name;
	private String email;
	private Role role;
	private boolean active = true;
	private List<String> assignedAreas;
	private CoordinatorApprovalStatus approvalStatus;
	private String preferredServiceArea;
	private String approvalRemarks;
	private LocalDateTime reviewedAt;
	private LocalDateTime createdAt;

	public UserProfileDTO(Long id, String name, String email, Role role, LocalDateTime createdAt) {
		this.id = id;
		this.name = name;
		this.email = email;
		this.role = role;
		this.active = true;
		this.assignedAreas = List.of();
		this.createdAt = createdAt;
	}
}
