package com.relieflink.services;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.relieflink.config.TrackingProperties;
import com.relieflink.models.TrackingSession;

@Service
public class TrackingDistanceServiceImpl implements TrackingDistanceService {

	private static final double EARTH_RADIUS_METERS = 6_371_000.0;

	@Autowired
	private TrackingProperties trackingProperties;

	@Override
	public double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLon = Math.toRadians(lon2 - lon1);
		double rLat1 = Math.toRadians(lat1);
		double rLat2 = Math.toRadians(lat2);

		double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
			+ Math.cos(rLat1) * Math.cos(rLat2) * Math.sin(dLon / 2.0) * Math.sin(dLon / 2.0);
		double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
		return EARTH_RADIUS_METERS * c;
	}

	@Override
	public DistanceEvaluation evaluateSegment(
			TrackingSession session,
			double newLat,
			double newLon,
			double newAccuracy,
			LocalDateTime newRecordedAt) {
		if (session.getLastLatitude() == null
				|| session.getLastLongitude() == null
				|| session.getLastRecordedAt() == null) {
			return new DistanceEvaluation(0.0, false, false);
		}
		if (newRecordedAt.isBefore(session.getLastRecordedAt())) {
			return new DistanceEvaluation(0.0, false, false);
		}

		double segmentMeters = haversineMeters(
			session.getLastLatitude().doubleValue(),
			session.getLastLongitude().doubleValue(),
			newLat,
			newLon
		);

		long dtSeconds = Duration.between(session.getLastRecordedAt(), newRecordedAt).getSeconds();
		if (dtSeconds <= 0 && segmentMeters > 200.0) {
			return new DistanceEvaluation(segmentMeters, false, true);
		}
		if (dtSeconds > 0 && segmentMeters > 200.0) {
			double speedMps = segmentMeters / dtSeconds;
			if (speedMps > trackingProperties.getMaxPlausibleSpeedMps()) {
				return new DistanceEvaluation(segmentMeters, false, true);
			}
		}

		if (newAccuracy > trackingProperties.getMaxAccuracyMeters()) {
			return new DistanceEvaluation(segmentMeters, false, false);
		}

		double effectiveDriftThreshold = Math.max(
			trackingProperties.getMinimumMovementMeters(),
			Math.min(newAccuracy * 0.5, 25.0)
		);
		if (segmentMeters < effectiveDriftThreshold) {
			return new DistanceEvaluation(segmentMeters, false, false);
		}

		return new DistanceEvaluation(segmentMeters, true, false);
	}
}
