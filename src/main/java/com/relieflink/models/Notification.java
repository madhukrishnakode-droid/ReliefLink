package com.relieflink.models;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
@Entity
@Table(
	name = "notifications",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_notif_recipient_event_key", columnNames = { "recipient_id", "event_key" })
	},
	indexes = {
		@Index(name = "idx_notif_recipient_read_created", columnList = "recipient_id, is_read, created_at"),
		@Index(name = "idx_notif_recipient_created", columnList = "recipient_id, created_at"),
		@Index(name = "idx_notif_created_at", columnList = "created_at")
	}
)
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "recipient_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_notification_recipient")
	)
	private User recipient;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 50, columnDefinition = "VARCHAR(50)")
	private NotificationType type;

	@NotBlank
	@Size(max = 200)
	@Column(nullable = false, length = 200)
	private String title;

	@NotBlank
	@Column(nullable = false, columnDefinition = "TEXT")
	private String message;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private NotificationSeverity severity = NotificationSeverity.INFO;

	@NotBlank
	@Size(max = 80)
	@Column(name = "entity_type", nullable = false, length = 80)
	private String entityType;

	@NotNull
	@Column(name = "entity_id", nullable = false)
	private Long entityId;

	@NotBlank
	@Size(max = 180)
	@Column(name = "event_key", nullable = false, length = 180)
	private String eventKey;

	@Column(name = "is_read", nullable = false)
	private boolean isRead = false;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "read_at")
	private LocalDateTime readAt;
}
