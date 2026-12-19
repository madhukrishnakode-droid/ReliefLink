package com.relieflink.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
	name = "tracking_locations",
	uniqueConstraints = {
		@UniqueConstraint(
			name = "uk_tracking_loc_session_event",
			columnNames = { "tracking_session_id", "client_event_id" }
		)
	},
	indexes = {
		@Index(
			name = "idx_tracking_loc_session_recorded",
			columnList = "tracking_session_id, device_recorded_at"
		),
		@Index(name = "idx_tracking_loc_received_at", columnList = "received_at")
	}
)
public class TrackingLocation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	@JoinColumn(
		name = "tracking_session_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_tracking_location_session")
	)
	private TrackingSession trackingSession;

	@NotNull
	@Column(nullable = false, precision = 10, scale = 7)
	private BigDecimal latitude;

	@NotNull
	@Column(nullable = false, precision = 10, scale = 7)
	private BigDecimal longitude;

	@NotNull
	@Column(nullable = false)
	private Double accuracy;

	private Double speed;

	private Double heading;

	@NotNull
	@Column(name = "device_recorded_at", nullable = false)
	private LocalDateTime deviceRecordedAt;

	@NotNull
	@Column(name = "received_at", nullable = false)
	private LocalDateTime receivedAt;

	@NotBlank
	@Size(max = 100)
	@Column(name = "client_event_id", nullable = false, length = 100)
	private String clientEventId;

	@Column(name = "sequence_number")
	private Long sequenceNumber;

	@Column(name = "segment_distance_meters", nullable = false)
	private Double segmentDistanceMeters = 0.0;

	@Column(name = "distance_counted", nullable = false)
	private boolean distanceCounted = false;

	@Column(name = "flagged_implausible", nullable = false)
	private boolean flaggedImplausible = false;
}
