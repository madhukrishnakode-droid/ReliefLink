package com.relieflink.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.models.AuditEvent;
import com.relieflink.repos.AuditEventRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditService {

    private final AuditEventRepo auditRepo;

    public Page<AuditEventDTO> getAuditEvents(
            Pageable pageable) {

        return auditRepo
            .findAllByOrderByCreatedAtDesc(pageable)
            .map(this::mapAuditEvent);
    }

    private AuditEventDTO mapAuditEvent(AuditEvent event) {

        return new AuditEventDTO(
            event.getId(),
            event.getActor().getId(),
            event.getEntityType(),
            event.getEntityId(),
            event.getAction(),
            event.getDescription(),
            event.getCreatedAt()
        );
    }
}