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
	name = "delivery_proofs",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_delivery_proof_dispatch_id", columnNames = "dispatch_id")
	},
	indexes = {
		@Index(name = "idx_delivery_proof_confirmed_by", columnList = "confirmed_by_id"),
		@Index(name = "idx_delivery_proof_status", columnList = "verification_status")
	}
)
public class DeliveryProof {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@NotNull
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
		name = "dispatch_id",
		nullable = false,
		foreignKey = @ForeignKey(name = "fk_delivery_proof_dispatch")
	)
	private DispatchTask dispatch;

	@JsonIgnore
	@ToString.Exclude
	@Column(name = "acknowledgement_code_hash")
	private String acknowledgementCodeHash;

	@Column(name = "acknowledgement_issued_at")
	private LocalDateTime acknowledgementIssuedAt;

	@Column(name = "acknowledgement_expires_at")
	private LocalDateTime acknowledgementExpiresAt;

	@Column(name = "acknowledgement_used_at")
	private LocalDateTime acknowledgementUsedAt;

	@Column(name = "acknowledgement_attempt_count", nullable = false)
	private int acknowledgementAttemptCount = 0;

	@Column(name = "acknowledgement_generation_count", nullable = false)
	private int acknowledgementGenerationCount = 0;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "verification_status", nullable = false, length = 30)
	private DeliveryVerificationStatus verificationStatus = DeliveryVerificationStatus.PENDING;

	@Enumerated(EnumType.STRING)
	@Column(name = "verification_method", length = 30)
	private VerificationMethod verificationMethod;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "submitted_by_id",
		foreignKey = @ForeignKey(name = "fk_delivery_proof_submitted_by")
	)
	private User submittedBy;

	@Column(name = "submitted_at")
	private LocalDateTime submittedAt;

	@Size(max = 1000)
	@Column(name = "review_request_reason", length = 1000)
	private String reviewRequestReason;

	@Size(max = 1000)
	@Column(name = "acknowledgement_notes", length = 1000)
	private String acknowledgementNotes;

	@Size(max = 500)
	@Column(name = "proof_url", length = 500)
	private String proofUrl;

	@Size(max = 255)
	@Column(name = "evidence_file_name", length = 255)
	private String evidenceFileName;

	@Size(max = 100)
	@Column(name = "evidence_content_type", length = 100)
	private String evidenceContentType;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "reviewed_by_id",
		foreignKey = @ForeignKey(name = "fk_delivery_proof_reviewed_by")
	)
	private User reviewedBy;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	@Size(max = 1000)
	@Column(name = "rejection_reason", length = 1000)
	private String rejectionReason;

	@Size(max = 1000)
	@Column(name = "review_remarks", length = 1000)
	private String reviewRemarks;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "confirmed_by_id",
		foreignKey = @ForeignKey(name = "fk_delivery_proof_confirmed_by")
	)
	private User confirmedBy;

	@Column(name = "confirmed_at")
	private LocalDateTime confirmedAt;

	@Column(columnDefinition = "TEXT")
	private String remarks;

	@Version
	private Long version;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;
}
