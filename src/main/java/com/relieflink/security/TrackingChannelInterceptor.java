package com.relieflink.security;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.relieflink.models.DispatchTask;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.UserRepo;
import com.relieflink.services.TrackingAuthorizationService;

@Component
public class TrackingChannelInterceptor implements ChannelInterceptor {

	private static final Pattern TRACKING_DEST_PATTERN = Pattern.compile(
		"^/user/queue/(?:tracking|tracking-status)/(\\d+)$"
	);

	@Autowired
	private JwtService jwtService;

	@Autowired
	private CustomUserDetailsService customUserDetailsService;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private TrackingAuthorizationService trackingAuthorizationService;

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (accessor == null) {
			return message;
		}

		StompCommand command = accessor.getCommand();
		if (StompCommand.CONNECT.equals(command)) {
			String authHeader = accessor.getFirstNativeHeader("Authorization");
			if (authHeader == null || !authHeader.startsWith("Bearer ")) {
				throw new AccessDeniedException("Missing Bearer token in STOMP CONNECT headers.");
			}
			String jwt = authHeader.substring(7).trim();
			if (jwt.isEmpty()) {
				throw new AccessDeniedException("Empty Bearer token in STOMP CONNECT headers.");
			}
			String username;
			try {
				username = jwtService.extractUsername(jwt);
			} catch (RuntimeException ex) {
				throw new AccessDeniedException("Invalid or expired JWT token for WebSocket connection.");
			}
			UserDetails userDetails = customUserDetailsService.loadUserByUsername(username);
			if (!userDetails.isEnabled() || !jwtService.isTokenValid(jwt, userDetails)) {
				throw new AccessDeniedException("WebSocket JWT authentication failed or account is disabled.");
			}
			UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
				userDetails,
				null,
				userDetails.getAuthorities()
			);
			accessor.setUser(auth);
		} else if (StompCommand.SUBSCRIBE.equals(command)) {
			if (accessor.getUser() == null || accessor.getUser().getName() == null) {
				throw new AccessDeniedException("WebSocket authentication is required before subscribing.");
			}
			String destination = accessor.getDestination();
			if (destination == null) {
				throw new AccessDeniedException("Subscription destination is required.");
			}
			Matcher matcher = TRACKING_DEST_PATTERN.matcher(destination);
			if (!matcher.matches()) {
				throw new AccessDeniedException("Unauthorized tracking subscription destination: " + destination);
			}
			Long taskId = Long.valueOf(matcher.group(1));
			String email = accessor.getUser().getName().trim().toLowerCase(Locale.ROOT);
			User user = userRepo.findByEmail(email)
				.orElseThrow(() -> new AccessDeniedException("Authenticated user not found."));
			if (!user.isActive()) {
				throw new AccessDeniedException("User account is deactivated.");
			}
			DispatchTask task = dispatchTaskRepo.findDetailsById(taskId)
				.orElseThrow(() -> new AccessDeniedException("Dispatch task not found."));
			if (!trackingAuthorizationService.canViewPreciseTracking(user, task)) {
				throw new AccessDeniedException("You are not authorized to subscribe to live tracking for Dispatch #" + taskId + ".");
			}
		} else if (StompCommand.SEND.equals(command)) {
			throw new AccessDeniedException("Direct STOMP location publishing is disabled; use the authenticated REST API.");
		}

		return message;
	}
}
