package com.relieflink.dto;

import java.time.LocalDateTime;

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
	private LocalDateTime createdAt;
}
