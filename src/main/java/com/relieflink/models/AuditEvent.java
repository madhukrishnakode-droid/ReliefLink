package com.relieflink.models;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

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
	name = "audit_events",
	indexes = {
		@Index(name = "idx_audit_events_actor", columnList = "actor_id"),
		@Index(name = "idx_audit_events_entity", columnList = "entity_type, entity_id"),
		@Index(name = "idx_audit_events_created_at", columnList = "created_at"),
		@Index(name = "idx_audit_events_action", columnList = "action"),
		@Index(name = "idx_audit_events_source", columnList = "source")
	}
)
public class AuditEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ToString.Exclude
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
		name = "actor_id",
		foreignKey = @ForeignKey(name = "fk_audit_event_actor")
	)
	private User actor;

	@NotBlank
	@Size(max = 80)
	@Column(name = "entity_type", nullable = false, length = 80)
	private String entityType;

	@NotNull
	@Column(name = "entity_id", nullable = false)
	private Long entityId;

	@NotBlank
	@Size(max = 80)
	@Column(nullable = false, length = 80)
	private String action;

	@Column(columnDefinition = "TEXT")
	private String description;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Size(max = 30)
	@Column(name = "actor_role_at_event", length = 30)
	private String actorRoleAtEvent;

	@Size(max = 120)
	@Column(name = "actor_name_at_event", length = 120)
	private String actorNameAtEvent;

	@Size(max = 20)
	@Column(name = "source", length = 20)
	private String source;
}
