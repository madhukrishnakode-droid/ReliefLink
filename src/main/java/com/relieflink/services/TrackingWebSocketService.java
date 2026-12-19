package com.relieflink.services;

import java.util.Collection;

import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.User;

public interface TrackingWebSocketService {

	void broadcastAfterCommit(DispatchTask task, TrackingBroadcastDTO payload);

	void broadcastToUsersAfterCommit(Collection<User> recipients, TrackingBroadcastDTO payload);
}
