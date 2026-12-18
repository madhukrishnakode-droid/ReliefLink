package com.relieflink.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryStatsDTO {

    private String category;
    private Long totalNeeds;
    private Long fulfilledNeeds;
}