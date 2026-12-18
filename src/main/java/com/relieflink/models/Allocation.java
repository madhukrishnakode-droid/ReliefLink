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
import jakarta.validation.constraints.DecimalMin;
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
	name = "allocations",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_allocations_request_id", columnNames = "request_id")
	},
	indexes = {
		@Index(name = "idx_allocations_need", columnList = "need_id"),
		@Index(name = "idx_allocations_offer", columnList = "offer_id"),
		@Index(name = "idx_allocations_created_by", columnList = "created_by_id"),
		@Index(name = "idx_allocations_cancelled_by", columnList = "cancelled_by_id"),
		@Index(name = "idx_allocations_status", columnList = "status")
	}
)
public class Allocation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "need_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_allocation_need")
	)
	private AidNeed need;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "offer_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_allocation_offer")
	)
	private ResourceOffer offer;

	@NotNull
	@DecimalMin(value = "0.01")
	@Column(name = "allocated_qty", nullable = false, precision = 12, scale = 2)
	private BigDecimal allocatedQty;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "created_by_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_allocation_created_by")
	)
	private User createdBy;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private AllocationStatus status = AllocationStatus.RESERVED;

	@Size(max = 100)
	@Column(name = "request_id", length = 100)
	private String requestId;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "cancelled_by_id",
		foreignKey = @ForeignKey(name = "fk_allocation_cancelled_by")
	)
	private User cancelledBy;

	@Column(name = "cancelled_at")
	private LocalDateTime cancelledAt;

	@Size(max = 1000)
	@Column(name = "cancellation_reason", length = 1000)
	private String cancellationReason;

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
	@OneToOne(mappedBy = "allocation")
	private DispatchTask dispatchTask;
}
