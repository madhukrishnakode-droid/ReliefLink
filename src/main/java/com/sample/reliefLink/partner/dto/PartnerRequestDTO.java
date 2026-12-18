package com.sample.reliefLink.partner.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PartnerRequestDTO {

    @NotBlank(message = "Organization name is required")
    @Size(min = 2, max = 150, message = "Organization name must be between 2 and 150 characters")
    private String name;

    @NotBlank(message = "Organization type is required")
    @Pattern(
        regexp = "^(?i)(NGO|GOVERNMENT|PRIVATE_ORGANIZATION|CHARITABLE_TRUST|COMMUNITY_GROUP|OTHER)$",
        message = "Organization type must be NGO, GOVERNMENT, PRIVATE_ORGANIZATION, CHARITABLE_TRUST, COMMUNITY_GROUP, or OTHER"
    )
    private String type;

    @NotBlank(message = "Contact person is required")
    @Size(min = 2, max = 100, message = "Contact person must be between 2 and 100 characters")
    private String contactPerson;

    @NotBlank(message = "Phone number is required")
    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Phone number must contain exactly 10 digits"
    )
    private String phone;

    @NotBlank(message = "Service area is required")
    @Size(min = 2, max = 150, message = "Service area must be between 2 and 150 characters")
    private String serviceArea;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must contain at least 8 characters")
    private String password;

    @Size(max = 100, message = "Registration number must not exceed 100 characters")
    private String registrationNumber;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @Size(max = 255, message = "Website must not exceed 255 characters")
    private String website;

    @Size(max = 500, message = "Verification document reference must not exceed 500 characters")
    private String verificationDocumentRef;

    @Size(max = 120, message = "Certificate number must not exceed 120 characters")
    private String certificateNumber;
}
