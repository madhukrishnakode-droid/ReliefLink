package com.relieflink.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AreaStatsDTO {

    private String area;
    private Long totalNeeds;
    private Long fulfilledNeeds;
}