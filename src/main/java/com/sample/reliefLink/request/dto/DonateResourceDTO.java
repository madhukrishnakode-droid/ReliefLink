package com.sample.reliefLink.request.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class DonateResourceDTO {

    private Long offerId;

    @NotNull(message = "Donation quantity is required")
    @DecimalMin(value = "0.01", message = "Donation quantity must be positive")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal quantity;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}
