package com.sample.reliefLink.partner.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PartnerRequestDTO {

    @NotBlank(message = "Organization name is required")
    private String name;

    @NotBlank(message = "Organization type is required")
    private String type;

    @NotBlank(message = "Contact person is required")
    private String contactPerson;

    @NotBlank(message = "Phone number is required")
    private String phone;

    @NotBlank(message = "Service area is required")
    private String serviceArea;
}
