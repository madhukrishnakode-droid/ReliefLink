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

import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;

import jakarta.persistence.LockModeType;

@Repository
public interface DispatchTaskRepo extends JpaRepository<DispatchTask, Long>, JpaSpecificationExecutor<DispatchTask> {

	Optional<DispatchTask> findByAllocationId(Long allocationId);

	@Override
	@EntityGraph(attributePaths = {
		"allocation",
		"allocation.need",
		"allocation.offer",
		"allocation.offer.partner",
		"volunteer",
		"assignedBy",
		"cancelledBy",
		"deliveryProof",
		"deliveryProof.submittedBy",
		"deliveryProof.reviewedBy",
		"deliveryProof.confirmedBy"
	})
	Page<DispatchTask> findAll(Specification<DispatchTask> spec, Pageable pageable);

	@Query("SELECT d FROM DispatchTask d "
		+ "JOIN FETCH d.allocation a "
		+ "JOIN FETCH a.need n "
		+ "JOIN FETCH a.offer o "
		+ "JOIN FETCH o.partner p "
		+ "LEFT JOIN FETCH d.volunteer v "
		+ "LEFT JOIN FETCH d.assignedBy ab "
		+ "LEFT JOIN FETCH d.cancelledBy cb "
		+ "LEFT JOIN FETCH d.deliveryProof dp "
		+ "LEFT JOIN FETCH dp.submittedBy "
		+ "LEFT JOIN FETCH dp.reviewedBy "
		+ "LEFT JOIN FETCH dp.confirmedBy "
		+ "WHERE d.id = :id")
	Optional<DispatchTask> findDetailsById(@Param("id") Long id);

	@Query("SELECT d FROM DispatchTask d "
		+ "JOIN FETCH d.allocation a "
		+ "JOIN FETCH a.need n "
		+ "JOIN FETCH a.offer o "
		+ "JOIN FETCH o.partner p "
		+ "JOIN FETCH d.volunteer v "
		+ "LEFT JOIN FETCH d.assignedBy ab "
		+ "LEFT JOIN FETCH d.cancelledBy cb "
		+ "LEFT JOIN FETCH d.deliveryProof dp "
		+ "LEFT JOIN FETCH dp.submittedBy "
		+ "LEFT JOIN FETCH dp.reviewedBy "
		+ "LEFT JOIN FETCH dp.confirmedBy "
		+ "WHERE d.id = :id AND v.id = :volunteerId")
	Optional<DispatchTask> findOwnedDetailsById(@Param("id") Long id, @Param("volunteerId") Long volunteerId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT d FROM DispatchTask d "
		+ "JOIN FETCH d.allocation a "
		+ "JOIN FETCH a.need n "
		+ "JOIN FETCH a.offer o "
		+ "JOIN FETCH o.partner p "
		+ "LEFT JOIN FETCH d.volunteer v "
		+ "WHERE d.id = :id")
	Optional<DispatchTask> findByIdForUpdate(@Param("id") Long id);

	@Query("SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END FROM DispatchTask d "
		+ "WHERE d.allocation.id = :allocationId AND d.status <> com.relieflink.models.DispatchStatus.CANCELLED")
	boolean existsActiveDispatchByAllocationId(@Param("allocationId") Long allocationId);

	long countByVolunteerIdAndStatusIn(Long volunteerId, Collection<DispatchStatus> statuses);

	@Query("SELECT d.volunteer.id, d.status, COUNT(d) FROM DispatchTask d "
		+ "WHERE d.volunteer.id IN :volunteerIds GROUP BY d.volunteer.id, d.status")
	List<Object[]> countGroupedByVolunteerAndStatus(@Param("volunteerIds") Collection<Long> volunteerIds);

	@Query("SELECT d FROM DispatchTask d "
		+ "JOIN FETCH d.allocation a "
		+ "JOIN FETCH a.offer o "
		+ "JOIN FETCH a.need n "
		+ "WHERE d.volunteer.id = :volunteerId "
		+ "AND d.status IN :statuses "
		+ "ORDER BY d.plannedPickupAt ASC")
	List<DispatchTask> findActiveCommitmentsByVolunteerId(
		@Param("volunteerId") Long volunteerId,
		@Param("statuses") Collection<DispatchStatus> statuses
	);

	@Query("SELECT d FROM DispatchTask d "
		+ "WHERE d.volunteer.id = :volunteerId "
		+ "AND d.status IN :statuses "
		+ "AND (:excludeDispatchId IS NULL OR d.id <> :excludeDispatchId) "
		+ "AND d.plannedPickupAt IS NOT NULL AND d.plannedDeliveryAt IS NOT NULL "
		+ "AND d.plannedPickupAt < :newDelivery AND d.plannedDeliveryAt > :newPickup")
	List<DispatchTask> findOverlappingTasksForVolunteer(
		@Param("volunteerId") Long volunteerId,
		@Param("statuses") Collection<DispatchStatus> statuses,
		@Param("excludeDispatchId") Long excludeDispatchId,
		@Param("newPickup") LocalDateTime newPickup,
		@Param("newDelivery") LocalDateTime newDelivery
	);
}
