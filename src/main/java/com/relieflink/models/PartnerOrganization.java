package com.relieflink.models;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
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
	name = "partner_organizations",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_partner_user_id", columnNames = "user_id")
	},
	indexes = {
		@Index(name = "idx_partner_verification_status", columnList = "verification_status"),
		@Index(name = "idx_partner_service_area", columnList = "service_area"),
		@Index(name = "idx_partner_name", columnList = "name"),
		@Index(name = "idx_partner_type", columnList = "type")
	}
)
public class PartnerOrganization {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "user_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_partner_user")
	)
	private User user;

	@NotBlank
	@Size(max = 160)
	@Column(nullable = false, length = 160)
	private String name;

	@NotBlank
	@Size(max = 80)
	@Column(nullable = false, length = 80)
	private String type;

	@NotBlank
	@Size(max = 120)
	@Column(name = "contact_person", nullable = false, length = 120)
	private String contactPerson;

	@NotBlank
	@Size(max = 30)
	@Column(name = "contact_number", nullable = false, length = 30)
	private String contactNumber;

	@NotBlank
	@Size(max = 160)
	@Column(name = "service_area", nullable = false, length = 160)
	private String serviceArea;

	@Size(max = 120)
	@Column(name = "certificate_number", length = 120)
	private String certificateNumber;

	@Size(max = 255)
	@Column(name = "certificate_file_name", length = 255)
	private String certificateFileName;

	@Size(max = 100)
	@Column(name = "certificate_content_type", length = 100)
	private String certificateContentType;

	@JsonIgnore
	@Size(max = 500)
	@Column(name = "certificate_storage_path", length = 500)
	private String certificateStoragePath;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "verification_status", nullable = false, length = 20)
	private VerificationStatus verificationStatus = VerificationStatus.PENDING;

	@Size(max = 1000)
	@Column(name = "verification_remarks", length = 1000)
	private String verificationRemarks;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "verified_by_id",
		foreignKey = @ForeignKey(name = "fk_partner_verified_by")
	)
	private User verifiedBy;

	@Column(name = "verified_at")
	private LocalDateTime verifiedAt;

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
	@OneToMany(mappedBy = "partner")
	private List<ResourceOffer> resourceOffers = new ArrayList<>();
}
