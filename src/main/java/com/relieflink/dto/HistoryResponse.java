package com.relieflink.dto;

import java.time.LocalDateTime;

import com.relieflink.enums.DispatchStatus;

public record HistoryResponse(

    Long historyId,

    Long dispatchId,

    DispatchStatus previousStatus,

    DispatchStatus newStatus,

    Long updatedById,

    String updatedByName,

    String remarks,

    LocalDateTime updatedAt

) {
}