package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import com.relieflink.models.AidNeed;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.UrgencyLevel;

@Repository
public interface AidNeedRepo extends JpaRepository<AidNeed, Long>, JpaSpecificationExecutor<AidNeed> {

	List<AidNeed> findByCreatedById(Long createdById);

	List<AidNeed> findByStatus(NeedStatus status);

	List<AidNeed> findByCategory(String category);

	List<AidNeed> findByUrgency(UrgencyLevel urgency);

	List<AidNeed> findByAreaContainingIgnoreCase(String area);

	List<AidNeed> findByStatusInAndValidUntilBefore(Collection<NeedStatus> statuses, LocalDateTime cutoff);

	@EntityGraph(attributePaths = { "createdBy", "verifiedBy" })
	Page<AidNeed> findAll(Specification<AidNeed> spec, Pageable pageable);

	@Query("SELECT n FROM AidNeed n JOIN FETCH n.createdBy LEFT JOIN FETCH n.verifiedBy WHERE n.id = :id")
	Optional<AidNeed> findDetailsById(@Param("id") Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT n FROM AidNeed n JOIN FETCH n.createdBy LEFT JOIN FETCH n.verifiedBy WHERE n.id = :id")
	Optional<AidNeed> findByIdForUpdate(@Param("id") Long id);

	@Query("SELECT n.status, COUNT(n) FROM AidNeed n GROUP BY n.status")
	List<Object[]> countGroupedByStatus();

	@Query("SELECT n.id, n.category, n.area, n.quantity, n.status, n.validUntil, n.urgency "
		+ "FROM AidNeed n WHERE n.status NOT IN :excludedStatuses")
	List<Object[]> findDashboardFulfilmentProjections(@Param("excludedStatuses") Collection<NeedStatus> excludedStatuses);

	@Query("SELECT n FROM AidNeed n JOIN FETCH n.createdBy LEFT JOIN FETCH n.verifiedBy "
		+ "WHERE n.status IN :activeStatuses AND (n.validUntil IS NULL OR n.validUntil > :now) "
		+ "ORDER BY CASE n.urgency "
		+ "WHEN com.relieflink.models.UrgencyLevel.CRITICAL THEN 1 "
		+ "WHEN com.relieflink.models.UrgencyLevel.HIGH THEN 2 "
		+ "WHEN com.relieflink.models.UrgencyLevel.MEDIUM THEN 3 "
		+ "ELSE 4 END ASC, n.validUntil ASC, n.id ASC")
	List<AidNeed> findTopUrgentActiveNeeds(
		@Param("activeStatuses") Collection<NeedStatus> activeStatuses,
		@Param("now") LocalDateTime now,
		Pageable pageable
	);

	@Query("SELECT n FROM AidNeed n ORDER BY n.createdAt DESC, n.id DESC")
	List<AidNeed> findAllOrderByCreatedAtDesc();

	@Query("SELECT n FROM AidNeed n WHERE n.status IN :statuses AND n.validUntil > :now AND n.validUntil <= :cutoff ORDER BY n.validUntil ASC, n.id ASC")
	List<AidNeed> findExpiringSoonNeeds(
		@Param("statuses") Collection<NeedStatus> statuses,
		@Param("now") LocalDateTime now,
		@Param("cutoff") LocalDateTime cutoff,
		Pageable pageable
	);

	long countByCreatedById(Long createdById);

	long countByCreatedByIdAndStatusIn(Long createdById, Collection<NeedStatus> statuses);
}
