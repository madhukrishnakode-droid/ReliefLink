package com.relieflink.services;

import java.util.List;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.AuditFilterDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.User;

public interface AuditService {

	void recordEvent(User actor, String entityType, Long entityId, String action, String description);

	List<AuditEventDTO> getEntityHistory(String entityType, Long entityId);

	PagedResponse<AuditEventDTO> getAuditEvents(
		AuditFilterDTO filter,
		int page,
		int size,
		String sort
	);

	AuditEventDTO getAuditEventById(Long id);

	ReportExportService.ExportedCsv exportAuditCsv(
		String coordinatorEmail,
		AuditFilterDTO filter,
		String sort
	);
}
