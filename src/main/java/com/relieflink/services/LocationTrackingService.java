package com.relieflink.services;

import com.relieflink.dto.LocationUpdateRequest;
import com.relieflink.dto.TrackingBroadcastDTO;

public interface LocationTrackingService {

	TrackingBroadcastDTO submitLocation(Long taskId, String volunteerEmail, LocationUpdateRequest request);
}
