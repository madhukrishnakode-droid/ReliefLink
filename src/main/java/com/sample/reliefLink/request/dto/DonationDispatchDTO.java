package com.sample.reliefLink.request.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DonationDispatchDTO {

    @NotBlank(message = "Volunteer name is required")
    @Size(min = 2, max = 150, message = "Volunteer name must be between 2 and 150 characters")
    private String volunteerName;
}
