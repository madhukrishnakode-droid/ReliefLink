package com.relieflink.dto;

import java.time.LocalDateTime;

import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerResponse {

	private Long id;
	private String name;
	private String type;
	private String contactPerson;
	private String contactNumber;
	private String serviceArea;
	private String certificateNumber;
	private String certificateFileName;
	private String certificateContentType;
	private boolean hasCertificate;
	private VerificationStatus verificationStatus;
	private String verificationRemarks;
	private LocalDateTime verifiedAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
