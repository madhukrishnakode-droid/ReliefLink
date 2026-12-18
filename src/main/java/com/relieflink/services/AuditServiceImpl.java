package com.relieflink.services;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.AuditFilterDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.PayloadTooLargeException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Service
public class AuditServiceImpl implements AuditService {

	private static final Set<String> ALLOWED_SORTS = Set.of("createdAt", "action", "entityType", "source", "id");
	private static final Set<String> ALLOWED_SOURCES = Set.of("USER", "SYSTEM");
	private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

	@Value("${app.reports.max-export-rows:5000}")
	private int maxExportRows;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired(required = false)
	private Clock clock = Clock.systemDefaultZone();

	@Override
	@Transactional
	public void recordEvent(User actor, String entityType, Long entityId, String action, String description) {
		AuditEvent event = new AuditEvent();
		event.setActor(actor);
		event.setEntityType(entityType);
		event.setEntityId(entityId);
		event.setAction(action);
		event.setDescription(description);
		if (actor != null) {
			event.setActorNameAtEvent(actor.getName());
			event.setActorRoleAtEvent(actor.getRole() != null ? actor.getRole().name() : null);
			event.setSource("USER");
		} else {
			event.setActorNameAtEvent("System Scheduler");
			event.setActorRoleAtEvent("SYSTEM");
			event.setSource("SYSTEM");
		}
		auditEventRepo.save(event);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditEventDTO> getEntityHistory(String entityType, Long entityId) {
		return auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(entityType, entityId)
			.stream()
			.map(this::toDTO)
			.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<AuditEventDTO> getAuditEvents(
			AuditFilterDTO filter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, ALLOWED_SORTS
		);
		Specification<AuditEvent> spec = buildSpecification(filter);
		Sort springSort = Sort.by(sortSpec.direction(), sortSpec.field())
			.and(Sort.by(Sort.Direction.DESC, "id"));
		Page<AuditEvent> result = auditEventRepo.findAll(spec, PageRequest.of(page, size, springSort));
		List<AuditEventDTO> content = result.getContent().stream().map(this::toDTO).toList();
		return new PagedResponse<>(
			content,
			result.getNumber(),
			result.getSize(),
			result.getTotalElements(),
			result.getTotalPages(),
			result.isFirst(),
			result.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public AuditEventDTO getAuditEventById(Long id) {
		if (id == null) {
			throw new BadRequestException("Audit event ID is required.");
		}
		AuditEvent event = auditEventRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Audit event not found with ID: " + id));
		return toDTO(event);
	}

	@Override
	@Transactional
	public ReportExportService.ExportedCsv exportAuditCsv(
			String coordinatorEmail,
			AuditFilterDTO filter,
			String sort) {
		User coordinator = userRepo.findByEmail(DispatchSupport.normalizeEmail(coordinatorEmail))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator not found."));
		if (coordinator.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only field coordinators can export audit history.");
		}

		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, ALLOWED_SORTS
		);
		Specification<AuditEvent> spec = buildSpecification(filter);
		Sort springSort = Sort.by(sortSpec.direction(), sortSpec.field())
			.and(Sort.by(Sort.Direction.DESC, "id"));

		Page<AuditEvent> pageResult = auditEventRepo.findAll(spec, PageRequest.of(0, maxExportRows + 1, springSort));
		List<AuditEvent> rows = pageResult.getContent();
		if (rows.size() > maxExportRows) {
			throw new PayloadTooLargeException(
				"Audit CSV export exceeds the maximum allowed limit of " + maxExportRows
					+ " rows. Apply narrower filters before exporting."
			);
		}

		StringBuilder csv = new StringBuilder();
		CsvSupport.appendRow(
			csv,
			"Audit ID",
			"Timestamp",
			"Source",
			"Actor ID",
			"Actor Name",
			"Actor Email",
			"Actor Role",
			"Action",
			"Entity Type",
			"Entity ID",
			"Description"
		);
		for (AuditEvent event : rows) {
			AuditEventDTO dto = toDTO(event);
			CsvSupport.appendRow(
				csv,
				dto.getId(),
				dto.getCreatedAt(),
				dto.getSource(),
				dto.getActorId(),
				dto.getActorName(),
				dto.getActorEmail(),
				dto.getActorRole(),
				dto.getAction(),
				dto.getEntityType(),
				dto.getEntityId(),
				dto.getDescription()
			);
		}

		recordEvent(
			coordinator,
			"AuditHistory",
			0L,
			"AUDIT_EXPORTED",
			"Coordinator exported " + rows.size() + " audit event(s) to CSV."
		);

		String filename = "relieflink-audit-history-" + LocalDate.now(clock).format(FILE_DATE_FMT) + ".csv";
		return new ReportExportService.ExportedCsv(
			csv.toString().getBytes(StandardCharsets.UTF_8),
			filename,
			rows.size()
		);
	}

	private Specification<AuditEvent> buildSpecification(AuditFilterDTO rawFilter) {
		AuditFilterDTO filter = rawFilter == null ? new AuditFilterDTO() : rawFilter;
		ReportFilterDTO rawDates = new ReportFilterDTO();
		rawDates.setFrom(filter.getFromDate());
		rawDates.setTo(filter.getToDate());
		ReportFilterDTO dateBounds = ReportValidationSupport.normalizeAndPopulateBounds(rawDates, "auditCreatedAt");

		String normalizedRole = null;
		if (filter.getActorRole() != null && !filter.getActorRole().isBlank()) {
			String candidate = filter.getActorRole().trim().toUpperCase(Locale.ROOT);
			if (!"SYSTEM".equals(candidate)) {
				candidate = ReportValidationSupport.parseEnum(Role.class, candidate, "actorRole").name();
			}
			normalizedRole = candidate;
		}

		String normalizedSource = null;
		if (filter.getSource() != null && !filter.getSource().isBlank()) {
			normalizedSource = filter.getSource().trim().toUpperCase(Locale.ROOT);
			if (!ALLOWED_SOURCES.contains(normalizedSource)) {
				throw new BadRequestException("Invalid source value '" + filter.getSource() + "'. Allowed: USER, SYSTEM.");
			}
		}

		String normalizedAction = trimOrNull(filter.getAction());
		String normalizedEntityType = trimOrNull(filter.getEntityType());
		String normalizedSearch = trimOrNull(filter.getSearch());
		final String finalRole = normalizedRole;
		final String finalSource = normalizedSource;

		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<AuditEvent, User> actorJoin = root.join("actor", JoinType.LEFT);

			if (filter.getActorId() != null) {
				predicates.add(cb.equal(actorJoin.get("id"), filter.getActorId()));
			}
			if (finalRole != null) {
				if ("SYSTEM".equals(finalRole)) {
					predicates.add(cb.or(
						cb.equal(cb.upper(root.get("actorRoleAtEvent")), "SYSTEM"),
						cb.isNull(root.get("actor"))
					));
				} else {
					predicates.add(cb.or(
						cb.equal(cb.upper(root.get("actorRoleAtEvent")), finalRole),
						cb.equal(cb.upper(actorJoin.get("role").as(String.class)), finalRole)
					));
				}
			}
			if (normalizedAction != null) {
				predicates.add(cb.equal(cb.upper(root.get("action")), normalizedAction.toUpperCase(Locale.ROOT)));
			}
			if (normalizedEntityType != null) {
				predicates.add(cb.equal(cb.upper(root.get("entityType")), normalizedEntityType.toUpperCase(Locale.ROOT)));
			}
			if (filter.getEntityId() != null) {
				predicates.add(cb.equal(root.get("entityId"), filter.getEntityId()));
			}
			if (finalSource != null) {
				if ("SYSTEM".equals(finalSource)) {
					predicates.add(cb.or(
						cb.equal(cb.upper(root.get("source")), "SYSTEM"),
						cb.and(cb.isNull(root.get("source")), cb.isNull(root.get("actor")))
					));
				} else {
					predicates.add(cb.or(
						cb.equal(cb.upper(root.get("source")), "USER"),
						cb.and(cb.isNull(root.get("source")), cb.isNotNull(root.get("actor")))
					));
				}
			}
			if (dateBounds.getFromBoundary() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), dateBounds.getFromBoundary()));
			}
			if (dateBounds.getToBoundaryExclusiveOrInclusive() != null) {
				if (dateBounds.isEndBoundaryExclusive()) {
					predicates.add(cb.lessThan(root.get("createdAt"), dateBounds.getToBoundaryExclusiveOrInclusive()));
				} else {
					predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), dateBounds.getToBoundaryExclusiveOrInclusive()));
				}
			}
			if (normalizedSearch != null) {
				String pattern = "%" + normalizedSearch.toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(root.get("action"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(root.get("entityType"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(root.get("actorNameAtEvent"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(actorJoin.get("name"), "")), pattern),
					cb.like(cb.lower(cb.coalesce(actorJoin.get("email"), "")), pattern)
				));
			}

			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

	private AuditEventDTO toDTO(AuditEvent event) {
		User actor = event.getActor();
		String resolvedSource = event.getSource();
		if (resolvedSource == null || resolvedSource.isBlank()) {
			resolvedSource = actor != null ? "USER" : "SYSTEM";
		}

		String actorName = actor != null
			? actor.getName()
			: (event.getActorNameAtEvent() != null ? event.getActorNameAtEvent() : "System Scheduler");
		String actorRole = event.getActorRoleAtEvent();
		if ((actorRole == null || actorRole.isBlank()) && actor != null && actor.getRole() != null) {
			actorRole = actor.getRole().name();
		} else if (actorRole == null || actorRole.isBlank()) {
			actorRole = actor != null ? null : "SYSTEM";
		}

		return new AuditEventDTO(
			event.getId(),
			actor != null ? actor.getId() : null,
			actorName,
			actor != null ? actor.getEmail() : "System",
			actorRole,
			resolvedSource,
			event.getEntityType(),
			event.getEntityId(),
			event.getAction(),
			event.getDescription(),
			event.getCreatedAt()
		);
	}

	private static String trimOrNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}
}
