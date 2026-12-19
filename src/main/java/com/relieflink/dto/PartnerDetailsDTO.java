package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PartnerDetailsDTO {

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
	private Long verifiedById;
	private String verifiedByName;
	private String verifiedByEmail;
	private String ownerName;
	private String ownerEmail;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> verificationHistory;
}
