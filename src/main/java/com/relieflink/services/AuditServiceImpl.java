package com.relieflink.services;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.User;
import com.relieflink.repos.AuditEventRepo;

@Service
public class AuditServiceImpl implements AuditService {

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Override
	@Transactional
	public void recordEvent(User actor, String entityType, Long entityId, String action, String description) {
		AuditEvent event = new AuditEvent();
		event.setActor(actor);
		event.setEntityType(entityType);
		event.setEntityId(entityId);
		event.setAction(action);
		event.setDescription(description);
		auditEventRepo.save(event);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditEventDTO> getEntityHistory(String entityType, Long entityId) {
		return auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(entityType, entityId)
			.stream()
			.map(event -> new AuditEventDTO(
				event.getId(),
				event.getActor() != null ? event.getActor().getName() : "System",
				event.getActor() != null ? event.getActor().getEmail() : null,
				event.getAction(),
				event.getDescription(),
				event.getCreatedAt()
			))
			.toList();
	}
}
