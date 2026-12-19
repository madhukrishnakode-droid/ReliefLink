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
	name = "resource_offers",
	indexes = {
		@Index(name = "idx_resource_offers_partner", columnList = "partner_id"),
		@Index(name = "idx_resource_offers_status", columnList = "status"),
		@Index(name = "idx_resource_offers_category_area", columnList = "category, area"),
		@Index(name = "idx_resource_offers_available_until", columnList = "available_until"),
		@Index(name = "idx_resource_offers_resource_name", columnList = "resource_name")
	}
)
public class ResourceOffer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "partner_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_resource_offer_partner")
	)
	private PartnerOrganization partner;

	@NotBlank
	@Size(max = 160)
	@Column(name = "resource_name", nullable = false, length = 160)
	private String resourceName;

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

	@NotBlank
	@Size(max = 160)
	@Column(nullable = false, length = 160)
	private String area;

	@DecimalMin("-90.0")
	@DecimalMax("90.0")
	@Column(name = "pickup_latitude", precision = 10, scale = 7)
	private BigDecimal pickupLatitude;

	@DecimalMin("-180.0")
	@DecimalMax("180.0")
	@Column(name = "pickup_longitude", precision = 10, scale = 7)
	private BigDecimal pickupLongitude;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "available_from")
	private LocalDateTime availableFrom;

	@Column(name = "available_until")
	private LocalDateTime availableUntil;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private OfferStatus status = OfferStatus.AVAILABLE;

	@Size(max = 1000)
	@Column(name = "withdrawal_reason", length = 1000)
	private String withdrawalReason;

	@Column(name = "withdrawn_at")
	private LocalDateTime withdrawnAt;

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
	@OneToMany(mappedBy = "offer")
	private List<Allocation> allocations = new ArrayList<>();
}
