package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DispatchDTO {

    private Long id;
    private Long allocationId;
    private String resourceName;
    private BigDecimal quantity;
    private String unit;
    private String area;
    private String status;
    private LocalDateTime plannedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime deliveredAt;
}