package com.relieflink.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.fasterxml.jackson.annotation.JsonIgnore;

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
import jakarta.persistence.OneToOne;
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
	name = "dispatch_tasks",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_dispatch_allocation_id", columnNames = "allocation_id")
	},
	indexes = {
		@Index(name = "idx_dispatch_volunteer", columnList = "volunteer_id"),
		@Index(name = "idx_dispatch_assigned_by", columnList = "assigned_by_id"),
		@Index(name = "idx_dispatch_status", columnList = "status"),
		@Index(name = "idx_dispatch_planned_delivery", columnList = "planned_delivery_at")
	}
)
public class DispatchTask {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "allocation_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_dispatch_allocation")
	)
	private Allocation allocation;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "volunteer_id",
		foreignKey = @ForeignKey(name = "fk_dispatch_volunteer")
	)
	private User volunteer;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "assigned_by_id",
		foreignKey = @ForeignKey(name = "fk_dispatch_assigned_by")
	)
	private User assignedBy;

	@Column(name = "assigned_at")
	private LocalDateTime assignedAt;

	@Column(name = "planned_pickup_at")
	private LocalDateTime plannedPickupAt;

	@Column(name = "planned_delivery_at")
	private LocalDateTime plannedDeliveryAt;

	@Column(name = "planned_at")
	private LocalDateTime plannedAt;

	@Column(name = "accepted_at")
	private LocalDateTime acceptedAt;

	@Column(name = "declined_at")
	private LocalDateTime declinedAt;

	@Size(max = 1000)
	@Column(name = "decline_reason", length = 1000)
	private String declineReason;

	@Column(name = "picked_up_at")
	private LocalDateTime pickedUpAt;

	@Size(max = 1000)
	@Column(name = "pickup_remarks", length = 1000)
	private String pickupRemarks;

	@Column(name = "delivered_at")
	private LocalDateTime deliveredAt;

	@Column(name = "reported_delivered_qty", precision = 12, scale = 2)
	private BigDecimal reportedDeliveredQty;

	@Size(max = 2000)
	@Column(name = "delivery_remarks", length = 2000)
	private String deliveryRemarks;

	@Column(name = "has_discrepancy", nullable = false)
	private boolean hasDiscrepancy = false;

	@Column(name = "discrepancy_resolved", nullable = false)
	private boolean discrepancyResolved = true;

	@Enumerated(EnumType.STRING)
	@Column(name = "discrepancy_type", length = 40)
	private DeliveryDiscrepancyType discrepancyType;

	@Column(name = "discrepancy_actual_qty", precision = 12, scale = 2)
	private BigDecimal discrepancyActualQty;

	@Size(max = 1000)
	@Column(name = "discrepancy_remarks", length = 1000)
	private String discrepancyRemarks;

	@Column(name = "discrepancy_reported_at")
	private LocalDateTime discrepancyReportedAt;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "cancelled_by_id",
		foreignKey = @ForeignKey(name = "fk_dispatch_cancelled_by")
	)
	private User cancelledBy;

	@Column(name = "cancelled_at")
	private LocalDateTime cancelledAt;

	@Size(max = 1000)
	@Column(name = "cancellation_reason", length = 1000)
	private String cancellationReason;

	@Column(columnDefinition = "TEXT")
	private String remarks;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private DispatchStatus status = DispatchStatus.ASSIGNED;

	@Version
	private Long version;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@JsonIgnore
	@ToString.Exclude
	@OneToOne(mappedBy = "dispatch")
	private DeliveryProof deliveryProof;
}
