package com.sample.reliefLink.audit.repository;

import com.sample.reliefLink.audit.entity.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, Long entityId);
    List<AuditEvent> findByActorIdOrderByCreatedAtDesc(Long actorId);
}
