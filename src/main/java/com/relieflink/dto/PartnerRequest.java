package com.relieflink.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerRequest {

    @NotBlank
    private String name;

    @NotBlank
    private String type;

    @NotBlank
    private String contactPerson;

    private String contactNumber;

    @NotBlank
    private String serviceArea;
}