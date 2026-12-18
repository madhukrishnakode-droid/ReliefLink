package com.relieflink.controllers;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.AuditFilterDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.services.AuditService;
import com.relieflink.services.ReportExportService;

@RestController
@RequestMapping("/api/coordinator/audit")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorAuditController {

	private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

	@Autowired
	private AuditService auditService;

	@GetMapping
	public ResponseEntity<PagedResponse<AuditEventDTO>> getAuditEvents(
			@RequestParam(required = false) Long actorId,
			@RequestParam(required = false) String actorRole,
			@RequestParam(required = false) String action,
			@RequestParam(required = false) String entityType,
			@RequestParam(required = false) Long entityId,
			@RequestParam(required = false) String source,
			@RequestParam(required = false) String fromDate,
			@RequestParam(required = false) String toDate,
			@RequestParam(required = false) String search,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			auditService.getAuditEvents(
				new AuditFilterDTO(actorId, actorRole, action, entityType, entityId, source, fromDate, toDate, search),
				page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<AuditEventDTO> getAuditEventById(@PathVariable Long id) {
		return ResponseEntity.ok(auditService.getAuditEventById(id));
	}

	@GetMapping("/export")
	public ResponseEntity<byte[]> exportAuditCsv(
			Authentication authentication,
			@RequestParam(required = false) Long actorId,
			@RequestParam(required = false) String actorRole,
			@RequestParam(required = false) String action,
			@RequestParam(required = false) String entityType,
			@RequestParam(required = false) Long entityId,
			@RequestParam(required = false) String source,
			@RequestParam(required = false) String fromDate,
			@RequestParam(required = false) String toDate,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String sort) {
		ReportExportService.ExportedCsv exported = auditService.exportAuditCsv(
			authentication.getName(),
			new AuditFilterDTO(actorId, actorRole, action, entityType, entityId, source, fromDate, toDate, search),
			sort
		);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(TEXT_CSV_UTF8);
		headers.setContentDisposition(ContentDisposition.attachment().filename(exported.filename(), StandardCharsets.UTF_8).build());
		headers.set("X-Content-Type-Options", "nosniff");
		headers.set("Cache-Control", "no-store");
		return ResponseEntity.ok().headers(headers).body(exported.bytes());
	}
}
