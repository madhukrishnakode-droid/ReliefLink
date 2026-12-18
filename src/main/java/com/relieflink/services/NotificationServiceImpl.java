package com.relieflink.services;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.relieflink.dto.NotificationDTO;
import com.relieflink.dto.NotificationReadResponseDTO;
import com.relieflink.dto.NotificationSummaryDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Notification;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.User;
import com.relieflink.repos.NotificationRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Predicate;

@Service
public class NotificationServiceImpl implements NotificationService {

	private static final int MAX_TITLE_LEN = 200;
	private static final int MAX_EVENT_KEY_LEN = 180;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Autowired(required = false)
	private Clock clock = Clock.systemDefaultZone();

	@Override
	@Transactional
	public void notifyUser(
			User recipient,
			NotificationType type,
			NotificationSeverity severity,
			String title,
			String message,
			String entityType,
			Long entityId,
			String eventKey) {
		if (recipient == null || recipient.getId() == null || type == null || entityType == null || entityId == null) {
			return;
		}
		String safeKey = truncate(eventKey, MAX_EVENT_KEY_LEN);
		if (safeKey == null || safeKey.isBlank()) {
			return;
		}
		if (notificationRepo.existsByRecipientIdAndEventKey(recipient.getId(), safeKey)) {
			return;
		}
		notificationRepo.save(buildEntity(recipient, type, severity, title, message, entityType, entityId, safeKey));
	}

	@Override
	@Transactional
	public void notifyUsers(
			Collection<User> recipients,
			NotificationType type,
			NotificationSeverity severity,
			String title,
			String message,
			String entityType,
			Long entityId,
			String eventKey) {
		if (recipients == null || recipients.isEmpty()) {
			return;
		}
		Map<Long, User> distinctRecipients = new LinkedHashMap<>();
		for (User recipient : recipients) {
			if (recipient != null && recipient.getId() != null) {
				distinctRecipients.putIfAbsent(recipient.getId(), recipient);
			}
		}
		for (User recipient : distinctRecipients.values()) {
			notifyUser(recipient, type, severity, title, message, entityType, entityId, eventKey);
		}
	}

	@Override
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public boolean tryCreateReminderNotification(
			User recipient,
			NotificationType type,
			NotificationSeverity severity,
			String title,
			String message,
			String entityType,
			Long entityId,
			String eventKey) {
		if (recipient == null || recipient.getId() == null || type == null || entityType == null || entityId == null) {
			return false;
		}
		String safeKey = truncate(eventKey, MAX_EVENT_KEY_LEN);
		if (safeKey == null || safeKey.isBlank()) {
			return false;
		}
		TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
		txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		try {
			Boolean inserted = txTemplate.execute(status -> {
				if (notificationRepo.existsByRecipientIdAndEventKey(recipient.getId(), safeKey)) {
					return Boolean.FALSE;
				}
				notificationRepo.saveAndFlush(
					buildEntity(recipient, type, severity, title, message, entityType, entityId, safeKey)
				);
				return Boolean.TRUE;
			});
			return Boolean.TRUE.equals(inserted);
		} catch (DataIntegrityViolationException ex) {
			return false;
		}
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<NotificationDTO> getNotifications(
			String userEmail,
			String readStatus,
			String type,
			String severity,
			String fromDate,
			String toDate,
			int page,
			int size) {
		User recipient = resolveUser(userEmail);
		ReportValidationSupport.validatePagination(page, size);

		Boolean readFilter = parseReadFilter(readStatus);
		NotificationType parsedType = (type == null || type.isBlank())
			? null
			: ReportValidationSupport.parseEnum(NotificationType.class, type, "type");
		NotificationSeverity parsedSeverity = (severity == null || severity.isBlank())
			? null
			: ReportValidationSupport.parseEnum(NotificationSeverity.class, severity, "severity");

		ReportFilterDTO rawDates = new ReportFilterDTO();
		rawDates.setFrom(fromDate);
		rawDates.setTo(toDate);
		ReportFilterDTO dateBounds = ReportValidationSupport.normalizeAndPopulateBounds(rawDates, "notificationCreatedAt");

		Specification<Notification> spec = (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("recipient").get("id"), recipient.getId()));
			if (readFilter != null) {
				predicates.add(cb.equal(root.get("isRead"), readFilter));
			}
			if (parsedType != null) {
				predicates.add(cb.equal(root.get("type"), parsedType));
			}
			if (parsedSeverity != null) {
				predicates.add(cb.equal(root.get("severity"), parsedSeverity));
			}
			if (dateBounds.getFromBoundary() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), dateBounds.getFromBoundary()));
			}
			if (dateBounds.getToBoundaryExclusiveOrInclusive() != null) {
				if (dateBounds.isEndBoundaryExclusive()) {
					predicates.add(cb.lessThan(root.get("createdAt"), dateBounds.getToBoundaryExclusiveOrInclusive()));
				} else {
					predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), dateBounds.getToBoundaryExclusiveOrInclusive()));
				}
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};

		Sort sort = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
		Page<Notification> result = notificationRepo.findAll(spec, PageRequest.of(page, size, sort));
		List<NotificationDTO> content = result.getContent().stream().map(this::toDTO).toList();
		return new PagedResponse<>(
			content,
			result.getNumber(),
			result.getSize(),
			result.getTotalElements(),
			result.getTotalPages(),
			result.isFirst(),
			result.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationSummaryDTO getSummary(String userEmail) {
		User recipient = resolveUser(userEmail);
		long unread = notificationRepo.countByRecipientIdAndIsReadFalse(recipient.getId());
		long total = notificationRepo.countByRecipientId(recipient.getId());
		List<NotificationDTO> latest = notificationRepo.findTop5ByRecipientIdOrderByCreatedAtDescIdDesc(recipient.getId())
			.stream()
			.map(this::toDTO)
			.toList();
		return new NotificationSummaryDTO(unread, total, latest);
	}

	@Override
	@Transactional(readOnly = true)
	public long getUnreadCount(String userEmail) {
		User recipient = resolveUser(userEmail);
		return notificationRepo.countByRecipientIdAndIsReadFalse(recipient.getId());
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationDTO getNotificationById(String userEmail, Long notificationId) {
		if (notificationId == null) {
			throw new BadRequestException("Notification ID is required.");
		}
		User recipient = resolveUser(userEmail);
		return toDTO(findOwnedOrThrow(recipient.getId(), notificationId));
	}

	@Override
	@Transactional
	public NotificationReadResponseDTO markAsRead(String userEmail, Long notificationId) {
		if (notificationId == null) {
			throw new BadRequestException("Notification ID is required.");
		}
		User recipient = resolveUser(userEmail);
		Notification notification = findOwnedOrThrow(recipient.getId(), notificationId);
		LocalDateTime readAt = notification.getReadAt();
		if (!notification.isRead()) {
			readAt = LocalDateTime.now(clock);
			notificationRepo.markAsReadByIdAndRecipientId(notificationId, recipient.getId(), readAt);
		}
		long unreadCount = notificationRepo.countByRecipientIdAndIsReadFalse(recipient.getId());
		return new NotificationReadResponseDTO(notification.getId(), true, readAt, unreadCount);
	}

	@Override
	@Transactional
	public NotificationReadResponseDTO markAllAsRead(String userEmail) {
		User recipient = resolveUser(userEmail);
		LocalDateTime now = LocalDateTime.now(clock);
		notificationRepo.markAllAsReadByRecipientId(recipient.getId(), now);
		long unreadCount = notificationRepo.countByRecipientIdAndIsReadFalse(recipient.getId());
		return new NotificationReadResponseDTO(null, true, now, unreadCount);
	}

	private User resolveUser(String userEmail) {
		return userRepo.findByEmail(DispatchSupport.normalizeEmail(userEmail))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
	}

	private Notification findOwnedOrThrow(Long recipientId, Long notificationId) {
		Optional<Notification> owned = notificationRepo.findByIdAndRecipientId(notificationId, recipientId);
		if (owned.isPresent()) {
			return owned.get();
		}
		if (notificationRepo.existsById(notificationId)) {
			throw new AccessDeniedException("You are not authorized to access another user's notification.");
		}
		throw new ResourceNotFoundException("Notification not found with ID: " + notificationId);
	}

	private Notification buildEntity(
			User recipient,
			NotificationType type,
			NotificationSeverity severity,
			String title,
			String message,
			String entityType,
			Long entityId,
			String eventKey) {
		Notification notification = new Notification();
		notification.setRecipient(recipient);
		notification.setType(type);
		notification.setSeverity(severity != null ? severity : NotificationSeverity.INFO);
		notification.setTitle(truncate(title, MAX_TITLE_LEN));
		notification.setMessage(message != null && !message.isBlank() ? message : title);
		notification.setEntityType(truncate(entityType, 80));
		notification.setEntityId(entityId);
		notification.setEventKey(eventKey);
		notification.setRead(false);
		return notification;
	}

	private NotificationDTO toDTO(Notification notification) {
		return new NotificationDTO(
			notification.getId(),
			notification.getType(),
			notification.getTitle(),
			notification.getMessage(),
			notification.getSeverity(),
			notification.getEntityType(),
			notification.getEntityId(),
			notification.isRead(),
			notification.getCreatedAt(),
			notification.getReadAt()
		);
	}

	private static Boolean parseReadFilter(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String upper = raw.trim().toUpperCase(Locale.ROOT);
		return switch (upper) {
			case "ALL" -> null;
			case "UNREAD", "FALSE" -> Boolean.FALSE;
			case "READ", "TRUE" -> Boolean.TRUE;
			default -> throw new BadRequestException("Invalid read filter '" + raw + "'. Allowed: ALL, UNREAD, READ.");
		};
	}

	private static String truncate(String value, int maxLen) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
	}
}
