package com.relieflink.services;

import java.util.List;

import com.relieflink.models.DispatchTask;
import com.relieflink.models.User;

public interface TrackingAuthorizationService {

	boolean canViewDeliverySummary(User user, DispatchTask task);

	boolean canViewPreciseTracking(User user, DispatchTask task);

	void requirePreciseTrackingAccess(User user, DispatchTask task);

	List<User> resolveAuthorizedLiveRecipients(DispatchTask task);
}
