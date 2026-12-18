package com.relieflink.repos;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.relieflink.models.AuditEvent;

public interface AuditEventRepo
        extends JpaRepository<AuditEvent, Long> {

    Page<AuditEvent> findAllByOrderByCreatedAtDesc(
        Pageable pageable
    );

    Page<AuditEvent> findByActorIdOrderByCreatedAtDesc(
        Long actorId,
        Pageable pageable
    );
}