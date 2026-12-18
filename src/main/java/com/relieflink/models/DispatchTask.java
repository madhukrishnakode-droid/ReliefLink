package com.relieflink.models;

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
		@Index(name = "idx_dispatch_status", columnList = "status")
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

	@Column(name = "planned_at")
	private LocalDateTime plannedAt;

	@Column(name = "accepted_at")
	private LocalDateTime acceptedAt;

	@Column(name = "picked_up_at")
	private LocalDateTime pickedUpAt;

	@Column(name = "delivered_at")
	private LocalDateTime deliveredAt;

	@Column(columnDefinition = "TEXT")
	private String remarks;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private DispatchStatus status = DispatchStatus.PENDING;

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
