package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AllocationDTO {

    private Long id;
    private Long needId;
    private Long offerId;
    private String category;
    private BigDecimal allocatedQty;
    private String unit;
    private String status;
    private LocalDateTime createdAt;
}