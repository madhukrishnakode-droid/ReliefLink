package com.relieflink.models;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.fasterxml.jackson.annotation.JsonIgnore;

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
import jakarta.persistence.OneToOne;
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
	name = "delivery_proofs",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_delivery_proof_dispatch_id", columnNames = "dispatch_id")
	},
	indexes = {
		@Index(name = "idx_delivery_proof_confirmed_by", columnList = "confirmed_by_id")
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
	@NotBlank
	@Column(name = "acknowledgement_code_hash", nullable = false)
	private String acknowledgementCodeHash;

	@Size(max = 500)
	@Column(name = "proof_url", length = 500)
	private String proofUrl;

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

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;
}
