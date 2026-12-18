package com.relieflink.repos;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.relieflink.models.AuditEvent;

@Repository
public interface AuditEventRepo extends JpaRepository<AuditEvent, Long> {

	@EntityGraph(attributePaths = { "actor" })
	List<AuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(String entityType, Long entityId);

	@Query("SELECT a FROM AuditEvent a LEFT JOIN FETCH a.actor ORDER BY a.createdAt DESC, a.id DESC")
	List<AuditEvent> findRecentWithActor(Pageable pageable);
}
