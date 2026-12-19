package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.models.TrackingSession;

public interface TrackingDistanceService {

	record DistanceEvaluation(
		double segmentMeters,
		boolean distanceCounted,
		boolean flaggedImplausible
	) {
	}

	double haversineMeters(double lat1, double lon1, double lat2, double lon2);

	DistanceEvaluation evaluateSegment(
		TrackingSession session,
		double newLat,
		double newLon,
		double newAccuracy,
		LocalDateTime newRecordedAt
	);
}
