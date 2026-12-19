package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.TrackingLocation;

@Repository
public interface TrackingLocationRepo extends JpaRepository<TrackingLocation, Long> {

	boolean existsByTrackingSessionIdAndClientEventId(Long trackingSessionId, String clientEventId);

	Optional<TrackingLocation> findTopByTrackingSessionIdOrderByDeviceRecordedAtDescIdDesc(Long trackingSessionId);

	List<TrackingLocation> findByTrackingSessionIdOrderByDeviceRecordedAtAscIdAsc(
		Long trackingSessionId,
		Pageable pageable
	);

	long countByTrackingSessionId(Long trackingSessionId);

	@Modifying
	@Query("""
		DELETE FROM TrackingLocation tl
		WHERE tl.receivedAt < :cutoff
		AND tl.trackingSession.endedAt IS NOT NULL
		AND tl.trackingSession.endedAt < :cutoff
	""")
	int deleteExpiredCompletedLocations(@Param("cutoff") LocalDateTime cutoff);
}
