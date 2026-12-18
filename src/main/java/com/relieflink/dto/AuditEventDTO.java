package com.relieflink.dto;

import java.time.LocalDateTime;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditEventDTO {

    private Long id;
    private Long actorId;
    private String entityType;
    private Long entityId;
    private String action;
    private String description;
    private LocalDateTime createdAt;
}