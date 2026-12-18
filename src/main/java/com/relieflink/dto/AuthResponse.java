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
public class AuthResponse {

	private String token;
	private String tokenType;
	private long expiresIn;
	private Long userId;
	private String name;
	private String email;
	private Role role;
	private boolean active = true;
	private List<String> assignedAreas;
	private CoordinatorApprovalStatus approvalStatus;
	private String preferredServiceArea;
	private String approvalRemarks;
	private LocalDateTime reviewedAt;

	public AuthResponse(
			String token,
			String tokenType,
			long expiresIn,
			Long userId,
			String name,
			String email,
			Role role) {
		this.token = token;
		this.tokenType = tokenType;
		this.expiresIn = expiresIn;
		this.userId = userId;
		this.name = name;
		this.email = email;
		this.role = role;
		this.active = true;
		this.assignedAreas = List.of();
	}
}
