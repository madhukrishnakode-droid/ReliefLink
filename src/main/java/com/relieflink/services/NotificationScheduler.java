package com.relieflink.services;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.relieflink.models.AidNeed;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.ResourceOfferRepo;

@Component
public class NotificationScheduler {

	private static final Set<NeedStatus> EXPIRING_NEED_STATUSES = Set.of(
		NeedStatus.PENDING,
		NeedStatus.OPEN,
		NeedStatus.PARTIALLY_ALLOCATED,
		NeedStatus.ALLOCATED,
		NeedStatus.PARTIALLY_FULFILLED
	);
	private static final Set<OfferStatus> EXPIRING_OFFER_STATUSES = Set.of(
		OfferStatus.AVAILABLE,
		OfferStatus.PARTIALLY_ALLOCATED,
		OfferStatus.ALLOCATED
	);
	private static final Set<DispatchStatus> PICKUP_REMINDER_STATUSES = Set.of(
		DispatchStatus.ASSIGNED,
		DispatchStatus.ACCEPTED
	);

	@Value("${relieflink.notifications.scheduler.enabled:true}")
	private boolean schedulerEnabled;

	@Value("${relieflink.notifications.scheduler.batch-size:100}")
	private int batchSize;

	@Value("${relieflink.notifications.expiry-reminder-hours:24}")
	private long expiryReminderHours;

	@Value("${relieflink.notifications.pickup-reminder-hours:2}")
	private long pickupReminderHours;

	@Value("${relieflink.notifications.delivery-reminder-hours:2}")
	private long deliveryReminderHours;

	@Value("${relieflink.notifications.verification-reminder-hours:24}")
	private long verificationReminderHours;

	@Value("${relieflink.notifications.overdue-cooldown-hours:24}")
	private long overdueCooldownHours;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private NotificationRecipientService recipientService;

	@Autowired
	private NotificationService notificationService;

	@Autowired(required = false)
	private Clock clock = Clock.systemDefaultZone();

	@Scheduled(fixedDelayString = "${relieflink.notifications.scheduler.interval-ms:300000}")
	public void runScheduledNotifications() {
		if (!schedulerEnabled) {
			return;
		}
		processScheduledNotifications();
	}

	public int processScheduledNotifications() {
		return processScheduledNotifications(LocalDateTime.now(clock));
	}

	public int processScheduledNotifications(LocalDateTime now) {
		int effectiveBatch = Math.max(1, batchSize);
		PageRequest limit = PageRequest.of(0, effectiveBatch);
		int created = 0;

		created += processExpiringNeeds(now, limit);
		created += processExpiringOffers(now, limit);
		created += processPickupReminders(now, limit);
		created += processDeliveryReminders(now, limit);
		created += processOverdueTasks(now, limit);
		created += processVerificationOverdueTasks(now, limit);
		return created;
	}

	private int processExpiringNeeds(LocalDateTime now, PageRequest limit) {
		LocalDateTime cutoff = now.plusHours(Math.max(1, expiryReminderHours));
		List<AidNeed> needs = aidNeedRepo.findExpiringSoonNeeds(EXPIRING_NEED_STATUSES, now, cutoff, limit);
		int created = 0;
		for (AidNeed need : needs) {
			List<User> coordinators = recipientService.getCoordinatorsForArea(need.getArea());
			if (coordinators.isEmpty()) {
				continue;
			}
			String eventKey = "NEED_EXPIRING:" + need.getId() + ":" + need.getValidUntil().toLocalDate();
			String title = "Community need approaching expiry";
			String msg = "Need #" + need.getId() + " (" + need.getCategory() + ", " + need.getArea()
				+ ") expires at " + need.getValidUntil() + ".";
			for (User coordinator : coordinators) {
				if (notificationService.tryCreateReminderNotification(
					coordinator,
					NotificationType.NEED_EXPIRING,
					NotificationSeverity.WARNING,
					title,
					msg,
					NeedValidationSupport.ENTITY_TYPE_NEED,
					need.getId(),
					eventKey
				)) {
					created++;
				}
			}
		}
		return created;
	}

	private int processExpiringOffers(LocalDateTime now, PageRequest limit) {
		LocalDateTime cutoff = now.plusHours(Math.max(1, expiryReminderHours));
		List<ResourceOffer> offers = resourceOfferRepo.findExpiringSoonOffers(EXPIRING_OFFER_STATUSES, now, cutoff, limit);
		int created = 0;
		for (ResourceOffer offer : offers) {
			User owner = recipientService.resolvePartnerOwner(offer).orElse(null);
			if (owner == null) {
				continue;
			}
			String eventKey = "OFFER_EXPIRING:" + offer.getId() + ":" + offer.getAvailableUntil().toLocalDate();
			String title = "Resource offer approaching expiry";
			String msg = "Your resource offer #" + offer.getId() + " (" + offer.getResourceName()
				+ ") expires at " + offer.getAvailableUntil() + ".";
			if (notificationService.tryCreateReminderNotification(
				owner,
				NotificationType.OFFER_EXPIRING,
				NotificationSeverity.WARNING,
				title,
				msg,
				OfferValidationSupport.ENTITY_TYPE_OFFER,
				offer.getId(),
				eventKey
			)) {
				created++;
			}
		}
		return created;
	}

	private int processPickupReminders(LocalDateTime now, PageRequest limit) {
		LocalDateTime cutoff = now.plusHours(Math.max(1, pickupReminderHours));
		List<DispatchTask> tasks = dispatchTaskRepo.findTasksWithUpcomingPickup(PICKUP_REMINDER_STATUSES, now, cutoff, limit);
		int created = 0;
		for (DispatchTask task : tasks) {
			User volunteer = recipientService.resolveAssignedVolunteer(task).orElse(null);
			if (volunteer == null) {
				continue;
			}
			String eventKey = "PICKUP_REMINDER:" + task.getId() + ":v" + volunteer.getId() + ":" + task.getPlannedPickupAt().toLocalDate();
			String title = "Upcoming resource pickup reminder";
			String msg = "Dispatch task #" + task.getId() + " (" + task.getAllocation().getNeed().getCategory()
				+ ") has a planned pickup at " + task.getPlannedPickupAt() + ".";
			if (notificationService.tryCreateReminderNotification(
				volunteer,
				NotificationType.PICKUP_REMINDER,
				NotificationSeverity.WARNING,
				title,
				msg,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				eventKey
			)) {
				created++;
			}
		}
		return created;
	}

	private int processDeliveryReminders(LocalDateTime now, PageRequest limit) {
		LocalDateTime cutoff = now.plusHours(Math.max(1, deliveryReminderHours));
		List<DispatchTask> tasks = dispatchTaskRepo.findTasksWithUpcomingDelivery(
			DispatchSupport.ACTIVE_DISPATCH_STATUSES, now, cutoff, limit
		);
		int created = 0;
		for (DispatchTask task : tasks) {
			User volunteer = recipientService.resolveAssignedVolunteer(task).orElse(null);
			LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(task);
			if (volunteer == null || deadline == null) {
				continue;
			}
			String eventKey = "DELIVERY_REMINDER:" + task.getId() + ":v" + volunteer.getId() + ":" + deadline.toLocalDate();
			String title = "Delivery deadline approaching";
			String msg = "Dispatch task #" + task.getId() + " (" + task.getAllocation().getNeed().getCategory()
				+ ") is scheduled for delivery by " + deadline + ".";
			if (notificationService.tryCreateReminderNotification(
				volunteer,
				NotificationType.DELIVERY_REMINDER,
				NotificationSeverity.WARNING,
				title,
				msg,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				eventKey
			)) {
				created++;
			}
		}
		return created;
	}

	private int processOverdueTasks(LocalDateTime now, PageRequest limit) {
		List<DispatchTask> tasks = dispatchTaskRepo.findOverdueTasksBatch(DispatchSupport.ACTIVE_DISPATCH_STATUSES, now, limit);
		long cooldown = Math.max(1, overdueCooldownHours);
		int created = 0;
		for (DispatchTask task : tasks) {
			LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(task);
			long overdueHours = deadline != null ? Math.max(0, Duration.between(deadline, now).toHours()) : 0L;
			long bucket = overdueHours / cooldown;
			String title = "Overdue dispatch task alert";
			String msg = "Dispatch task #" + task.getId() + " (" + task.getAllocation().getNeed().getCategory()
				+ ") passed its delivery deadline (" + deadline + ").";

			User currentVolunteer = recipientService.resolveAssignedVolunteer(task).orElse(null);
			if (currentVolunteer != null) {
				String volunteerKey = "TASK_OVERDUE:" + task.getId() + ":v" + currentVolunteer.getId() + ":b" + bucket;
				if (notificationService.tryCreateReminderNotification(
					currentVolunteer,
					NotificationType.TASK_OVERDUE,
					NotificationSeverity.CRITICAL,
					title,
					msg,
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					task.getId(),
					volunteerKey
				)) {
					created++;
				}
			}

			String coordKey = "TASK_OVERDUE:" + task.getId() + ":coord:b" + bucket;
			for (User coordinator : recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea())) {
				if (notificationService.tryCreateReminderNotification(
					coordinator,
					NotificationType.TASK_OVERDUE,
					NotificationSeverity.CRITICAL,
					title,
					msg,
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					task.getId(),
					coordKey
				)) {
					created++;
				}
			}
		}
		return created;
	}

	private int processVerificationOverdueTasks(LocalDateTime now, PageRequest limit) {
		long thresholdHours = Math.max(1, verificationReminderHours);
		long cooldown = Math.max(1, overdueCooldownHours);
		LocalDateTime cutoff = now.minusHours(thresholdHours);
		List<DispatchTask> tasks = dispatchTaskRepo.findVerificationOverdueTasksBatch(cutoff, limit);
		int created = 0;
		for (DispatchTask task : tasks) {
			List<User> coordinators = recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea());
			if (coordinators.isEmpty()) {
				continue;
			}
			long hoursSinceDelivery = Math.max(thresholdHours, Duration.between(task.getDeliveredAt(), now).toHours());
			long bucket = (hoursSinceDelivery - thresholdHours) / cooldown;
			String eventKey = "VERIFICATION_OVERDUE:" + task.getId() + ":b" + bucket;
			String title = "Delivery verification pending review";
			String msg = "Dispatch task #" + task.getId() + " (" + task.getAllocation().getNeed().getCategory()
				+ ") was delivered at " + task.getDeliveredAt() + " and is awaiting verification.";
			for (User coordinator : coordinators) {
				if (notificationService.tryCreateReminderNotification(
					coordinator,
					NotificationType.VERIFICATION_OVERDUE,
					NotificationSeverity.WARNING,
					title,
					msg,
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					task.getId(),
					eventKey
				)) {
					created++;
				}
			}
		}
		return created;
	}
}
