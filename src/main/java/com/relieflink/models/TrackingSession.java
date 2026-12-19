package com.relieflink.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.annotations.UpdateTimestamp;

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
import jakarta.persistence.Version;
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
	name = "tracking_sessions",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_tracking_session_active_task", columnNames = "active_dispatch_task_id")
	},
	indexes = {
		@Index(name = "idx_tracking_session_dispatch_task", columnList = "dispatch_task_id"),
		@Index(name = "idx_tracking_session_volunteer", columnList = "volunteer_id"),
		@Index(name = "idx_tracking_session_status", columnList = "status"),
		@Index(name = "idx_tracking_session_last_loc", columnList = "last_location_at")
	}
)
public class TrackingSession {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	@JoinColumn(
		name = "dispatch_task_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_tracking_session_dispatch")
	)
	private DispatchTask dispatchTask;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	@JoinColumn(
		name = "volunteer_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_tracking_session_volunteer")
	)
	private User volunteer;

	/**
	 * Non-null (= dispatchTask.id) only while the session is active, allowing MySQL unique
	 * enforcement of at most one active session per dispatch task while preserving history.
	 */
	@Column(name = "active_dispatch_task_id")
	private Long activeDispatchTaskId;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private TrackingStatus status = TrackingStatus.WAITING_FOR_LOCATION;

	@NotNull
	@Column(name = "started_at", nullable = false)
	private LocalDateTime startedAt;

	@Column(name = "ended_at")
	private LocalDateTime endedAt;

	@Column(name = "last_location_at")
	private LocalDateTime lastLocationAt;

	@Column(name = "last_heartbeat_at")
	private LocalDateTime lastHeartbeatAt;

	@Column(name = "last_latitude", precision = 10, scale = 7)
	private BigDecimal lastLatitude;

	@Column(name = "last_longitude", precision = 10, scale = 7)
	private BigDecimal lastLongitude;

	@Column(name = "last_accuracy")
	private Double lastAccuracy;

	@Column(name = "last_speed")
	private Double lastSpeed;

	@Column(name = "last_heading")
	private Double lastHeading;

	@Column(name = "last_recorded_at")
	private LocalDateTime lastRecordedAt;

	@Column(name = "total_distance_meters", nullable = false)
	private Double totalDistanceMeters = 0.0;

	@Column(name = "point_count", nullable = false)
	private Integer pointCount = 0;

	@Column(name = "signal_lost_notified", nullable = false)
	private boolean signalLostNotified = false;

	@Column(name = "permission_denied_notified", nullable = false)
	private boolean permissionDeniedNotified = false;

	@Size(max = 1000)
	@Column(name = "stop_reason", length = 1000)
	private String stopReason;

	@Version
	private Long version;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;
}
