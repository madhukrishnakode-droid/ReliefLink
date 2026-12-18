package com.relieflink.models;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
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
	name = "users",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_users_email", columnNames = "email")
	},
	indexes = {
		@Index(name = "idx_users_role", columnList = "role")
	}
)
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotBlank
	@Size(max = 120)
	@Column(nullable = false, length = 120)
	private String name;

	@NotBlank
	@Email
	@Size(max = 180)
	@Column(nullable = false, length = 180)
	private String email;

	@JsonIgnore
	@ToString.Exclude
	@NotBlank
	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role;

	@Column(name = "is_active", nullable = false, columnDefinition = "BIT(1) NOT NULL DEFAULT b'1'")
	private boolean active = true;

	@Column(name = "assigned_areas", columnDefinition = "TEXT")
	private String assignedAreas;

	@Enumerated(EnumType.STRING)
	@Column(name = "approval_status", length = 20, columnDefinition = "VARCHAR(20)")
	private CoordinatorApprovalStatus approvalStatus;

	@Size(max = 160)
	@Column(name = "requested_area", length = 160)
	private String requestedArea;

	@Size(max = 500)
	@Column(name = "approval_remarks", length = 500)
	private String approvalRemarks;

	@Column(name = "reviewed_by_id")
	private Long reviewedById;

	@Size(max = 120)
	@Column(name = "reviewed_by_name", length = 120)
	private String reviewedByName;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@JsonIgnore
	@ToString.Exclude
	@OneToOne(mappedBy = "user")
	private PartnerOrganization partnerOrganization;

	@JsonIgnore
	@ToString.Exclude
	@OneToMany(mappedBy = "createdBy")
	private List<AidNeed> aidNeeds = new ArrayList<>();

	@JsonIgnore
	@ToString.Exclude
	@OneToMany(mappedBy = "volunteer")
	private List<DispatchTask> dispatchTasks = new ArrayList<>();

	@JsonIgnore
	@ToString.Exclude
	@OneToMany(mappedBy = "actor")
	private List<AuditEvent> auditEvents = new ArrayList<>();

	@PrePersist
	@PreUpdate
	public void normalizeFields() {
		if (email != null) {
			email = email.trim().toLowerCase(Locale.ROOT);
		}
		if (name != null) {
			name = name.trim();
		}
		if (requestedArea != null) {
			String trimmed = requestedArea.trim();
			requestedArea = trimmed.isEmpty() ? null : trimmed;
		}
	}

	public List<String> getAssignedAreaList() {
		return CoordinatorAreaSupport.parseStoredAreas(assignedAreas);
	}

	public void setAssignedAreaList(List<String> areas) {
		this.assignedAreas = CoordinatorAreaSupport.serializeAreas(areas);
	}

	public CoordinatorApprovalStatus resolveCoordinatorApprovalStatus() {
		if (this.role != Role.COORDINATOR) {
			return null;
		}
		return this.approvalStatus != null ? this.approvalStatus : CoordinatorApprovalStatus.APPROVED;
	}

	public boolean isCoordinatorApproved() {
		return this.role == Role.COORDINATOR
			&& this.active
			&& resolveCoordinatorApprovalStatus() == CoordinatorApprovalStatus.APPROVED;
	}
}
