package com.relieflink.repos;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface TrackingSessionRepo extends JpaRepository<TrackingSession, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT ts FROM TrackingSession ts WHERE ts.dispatchTask.id = :taskId AND ts.activeDispatchTaskId IS NOT NULL")
	Optional<TrackingSession> findActiveByDispatchTaskIdForUpdate(@Param("taskId") Long taskId);

	@Query("""
		SELECT ts FROM TrackingSession ts
		JOIN FETCH ts.dispatchTask dt
		JOIN FETCH ts.volunteer v
		WHERE dt.id = :taskId AND ts.activeDispatchTaskId IS NOT NULL
	""")
	Optional<TrackingSession> findActiveWithDetailsByDispatchTaskId(@Param("taskId") Long taskId);

	@Query("""
		SELECT ts FROM TrackingSession ts
		JOIN FETCH ts.dispatchTask dt
		JOIN FETCH ts.volunteer v
		WHERE dt.id = :taskId
		ORDER BY ts.startedAt DESC, ts.id DESC
	""")
	List<TrackingSession> findHistoryByDispatchTaskId(@Param("taskId") Long taskId);

	@Query("""
		SELECT ts FROM TrackingSession ts
		JOIN FETCH ts.dispatchTask dt
		JOIN FETCH dt.allocation a
		JOIN FETCH a.need n
		JOIN FETCH a.offer o
		JOIN FETCH o.partner p
		JOIN FETCH ts.volunteer v
		WHERE v.id = :volunteerId AND ts.activeDispatchTaskId IS NOT NULL
		ORDER BY ts.startedAt DESC
	""")
	List<TrackingSession> findActiveByVolunteerId(@Param("volunteerId") Long volunteerId);

	@Query("""
		SELECT ts FROM TrackingSession ts
		JOIN FETCH ts.dispatchTask dt
		JOIN FETCH dt.allocation a
		JOIN FETCH a.need n
		JOIN FETCH a.offer o
		JOIN FETCH o.partner p
		JOIN FETCH ts.volunteer v
		WHERE ts.activeDispatchTaskId IS NOT NULL AND ts.status IN :statuses
	""")
	List<TrackingSession> findAllActiveByStatuses(@Param("statuses") Collection<TrackingStatus> statuses);

	List<TrackingSession> findByDispatchTaskIdInOrderByStartedAtDescIdDesc(Collection<Long> dispatchTaskIds);
}
