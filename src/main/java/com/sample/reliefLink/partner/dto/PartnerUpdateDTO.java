package com.sample.reliefLink.partner.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PartnerUpdateDTO {

    @Size(min = 2, max = 150, message = "Organization name must be between 2 and 150 characters")
    @Pattern(regexp = ".*\\S.*", message = "Organization name cannot be blank")
    private String name;

    @Size(min = 2, max = 100, message = "Contact person must be between 2 and 100 characters")
    @Pattern(regexp = ".*\\S.*", message = "Contact person cannot be blank")
    private String contactPerson;

    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Phone number must contain 10 digits"
    )
    private String phone;

    @Size(min = 2, max = 150, message = "Service area must be between 2 and 150 characters")
    @Pattern(regexp = ".*\\S.*", message = "Service area cannot be blank")
    private String serviceArea;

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
