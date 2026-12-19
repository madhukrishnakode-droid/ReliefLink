package com.relieflink.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
	name = "aid_needs",
	indexes = {
		@Index(name = "idx_aid_needs_created_by", columnList = "created_by_id"),
		@Index(name = "idx_aid_needs_status", columnList = "status"),
		@Index(name = "idx_aid_needs_category_area", columnList = "category, area"),
		@Index(name = "idx_aid_needs_urgency", columnList = "urgency"),
		@Index(name = "idx_aid_needs_valid_until", columnList = "valid_until")
	}
)
public class AidNeed {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "created_by_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_aid_need_created_by")
	)
	private User createdBy;

	@NotBlank
	@Size(max = 80)
	@Column(nullable = false, length = 80)
	private String category;

	@NotNull
	@DecimalMin(value = "0.01")
	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal quantity;

	@NotBlank
	@Size(max = 40)
	@Column(nullable = false, length = 40)
	private String unit;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UrgencyLevel urgency;

	@NotBlank
	@Size(max = 160)
	@Column(nullable = false, length = 160)
	private String area;

	@DecimalMin("-90.0")
	@DecimalMax("90.0")
	@Column(name = "delivery_latitude", precision = 10, scale = 7)
	private BigDecimal deliveryLatitude;

	@DecimalMin("-180.0")
	@DecimalMax("180.0")
	@Column(name = "delivery_longitude", precision = 10, scale = 7)
	private BigDecimal deliveryLongitude;

	@Size(max = 50)
	@Column(name = "household_size_band", length = 50)
	private String householdSizeBand;

	@Column(columnDefinition = "TEXT")
	private String description;

	@NotNull
	@Column(name = "valid_until", nullable = false)
	private LocalDateTime validUntil;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private NeedStatus status = NeedStatus.PENDING;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "verified_by_id",
		foreignKey = @ForeignKey(name = "fk_aid_need_verified_by")
	)
	private User verifiedBy;

	@Column(name = "verified_at")
	private LocalDateTime verifiedAt;

	@Size(max = 1000)
	@Column(name = "verification_remarks", length = 1000)
	private String verificationRemarks;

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
	@OneToMany(mappedBy = "need")
	private List<Allocation> allocations = new ArrayList<>();
}
