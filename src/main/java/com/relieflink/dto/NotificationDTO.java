package com.relieflink.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDTO {

    private String type;
    private String message;
    private String priority;
    private Long entityId;
}