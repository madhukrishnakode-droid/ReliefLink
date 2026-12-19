package com.relieflink.services;

import java.util.Collection;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.User;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class TrackingWebSocketServiceImpl implements TrackingWebSocketService {

	@Autowired
	private SimpMessagingTemplate messagingTemplate;

	@Autowired
	private TrackingAuthorizationService trackingAuthorizationService;

	@Override
	public void broadcastAfterCommit(DispatchTask task, TrackingBroadcastDTO payload) {
		if (task == null || payload == null) {
			return;
		}
		List<String> recipientEmails = trackingAuthorizationService.resolveAuthorizedLiveRecipients(task).stream()
			.map(User::getEmail)
			.toList();
		dispatchAfterCommit(recipientEmails, payload);
	}

	@Override
	public void broadcastToUsersAfterCommit(Collection<User> recipients, TrackingBroadcastDTO payload) {
		if (recipients == null || recipients.isEmpty() || payload == null) {
			return;
		}
		List<String> recipientEmails = recipients.stream()
			.filter(u -> u != null && u.isActive() && u.getEmail() != null)
			.map(User::getEmail)
			.distinct()
			.toList();
		dispatchAfterCommit(recipientEmails, payload);
	}

	private void dispatchAfterCommit(List<String> recipientEmails, TrackingBroadcastDTO payload) {
		if (recipientEmails.isEmpty()) {
			return;
		}
		Runnable sendAction = () -> sendToRecipients(recipientEmails, payload);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					sendAction.run();
				}
			});
		} else {
			sendAction.run();
		}
	}

	private void sendToRecipients(List<String> recipientEmails, TrackingBroadcastDTO payload) {
		Long taskId = payload.getDispatchTaskId();
		for (String email : recipientEmails) {
			try {
				messagingTemplate.convertAndSendToUser(email, "/queue/tracking/" + taskId, payload);
				messagingTemplate.convertAndSendToUser(email, "/queue/tracking-status/" + taskId, payload);
			} catch (Exception ex) {
				log.warn("Failed to send tracking WebSocket message to {} for task {}: {}", email, taskId, ex.getMessage());
			}
		}
	}
}
