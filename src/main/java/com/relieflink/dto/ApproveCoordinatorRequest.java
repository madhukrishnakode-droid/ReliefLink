package com.relieflink.dto;

import java.util.List;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApproveCoordinatorRequest {

	@Size(max = 500, message = "Remarks must not exceed 500 characters.")
	private String remarks;

	private List<String> assignedAreas;
}
