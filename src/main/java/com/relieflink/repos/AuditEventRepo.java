package com.relieflink.repos;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.AuditEvent;

@Repository
public interface AuditEventRepo extends JpaRepository<AuditEvent, Long>, JpaSpecificationExecutor<AuditEvent> {

	@Override
	@EntityGraph(attributePaths = { "actor" })
	Page<AuditEvent> findAll(Specification<AuditEvent> spec, Pageable pageable);

	@EntityGraph(attributePaths = { "actor" })
	Optional<AuditEvent> findDetailsById(Long id);

	@EntityGraph(attributePaths = { "actor" })
	List<AuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(String entityType, Long entityId);

	@Query("SELECT a FROM AuditEvent a LEFT JOIN FETCH a.actor ORDER BY a.createdAt DESC, a.id DESC")
	List<AuditEvent> findRecentWithActor(Pageable pageable);

	@Query("SELECT a.actor.id, a.action, COUNT(a) FROM AuditEvent a "
		+ "WHERE a.actor IS NOT NULL AND a.action IN :actions "
		+ "GROUP BY a.actor.id, a.action")
	List<Object[]> countHistoricalActionsByActor(@Param("actions") Collection<String> actions);

	long countByActorId(Long actorId);
}
