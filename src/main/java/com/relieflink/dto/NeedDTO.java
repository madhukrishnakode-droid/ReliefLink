package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NeedDTO {

    private Long id;
    private String category;
    private BigDecimal quantity;
    private String unit;
    private String urgency;
    private String area;
    private String status;
    private LocalDateTime validUntil;
}