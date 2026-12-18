package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.AuditEvent;

@Repository
public interface AuditEventRepo extends JpaRepository<AuditEvent, Long> {

}
