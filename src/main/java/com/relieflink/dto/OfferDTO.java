package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OfferDTO {

    private Long id;
    private String partnerName;
    private String resourceName;
    private String category;
    private BigDecimal quantity;
    private String unit;
    private String area;
    private String status;
    private LocalDateTime availableUntil;
}