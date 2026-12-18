package com.relieflink.services;

import java.util.List;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.models.User;

public interface AuditService {

	void recordEvent(User actor, String entityType, Long entityId, String action, String description);

	List<AuditEventDTO> getEntityHistory(String entityType, Long entityId);
}
