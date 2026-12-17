package com.sample.reliefLink.offer.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResourceQuantityUpdateDTO {

    @NotNull(message = "Quantity is required")

    @DecimalMin(
        value = "0.01",
        message = "Quantity must be positive"
    )

    @Digits(integer = 13, fraction = 2)
    private BigDecimal quantity;
}
