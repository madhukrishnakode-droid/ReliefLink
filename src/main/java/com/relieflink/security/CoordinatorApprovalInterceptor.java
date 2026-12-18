package com.relieflink.security;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class CoordinatorApprovalInterceptor implements HandlerInterceptor {

	@Autowired
	private UserRepo userRepo;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			return true;
		}
		boolean isCoordinator = authentication.getAuthorities().stream()
			.anyMatch(auth -> "ROLE_COORDINATOR".equals(auth.getAuthority()));
		if (!isCoordinator) {
			return true;
		}

		String email = authentication.getName() == null
			? ""
			: authentication.getName().trim().toLowerCase(Locale.ROOT);
		User coordinator = userRepo.findByEmail(email)
			.orElseThrow(() -> new AccessDeniedException("Authenticated Field Coordinator account not found."));
		if (coordinator.getRole() != Role.COORDINATOR) {
			return true;
		}

		CoordinatorApprovalStatus status = coordinator.resolveCoordinatorApprovalStatus();
		if (status == CoordinatorApprovalStatus.PENDING) {
			throw new AccessDeniedException(
				"Your Field Coordinator registration is pending administrator approval. Operational access is disabled until approved."
			);
		}
		if (status == CoordinatorApprovalStatus.REJECTED) {
			throw new AccessDeniedException(
				"Your Field Coordinator registration was rejected. Review feedback and resubmit your preferred service area before accessing operational tools."
			);
		}
		return true;
	}
}
