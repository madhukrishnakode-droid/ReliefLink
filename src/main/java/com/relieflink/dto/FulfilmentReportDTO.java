package com.relieflink.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FulfilmentReportDTO {

    private Long totalNeeds;
    private Long openNeeds;
    private Long partiallyFulfilledNeeds;
    private Long fulfilledNeeds;
    private Long expiredNeeds;
    private double fulfilmentRate;
}