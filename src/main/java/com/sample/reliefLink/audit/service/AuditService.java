package com.sample.reliefLink.audit.service;

import com.sample.reliefLink.audit.entity.AuditEvent;
import com.sample.reliefLink.audit.repository.AuditEventRepository;
import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;
    private final AppUserRepository appUserRepository;

    public AuditService(
            AuditEventRepository auditEventRepository,
            AppUserRepository appUserRepository) {
        this.auditEventRepository = auditEventRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public void recordUserAction(
            Long actorId,
            String actorEmail,
            String entityType,
            Long entityId,
            String action,
            String description) {
        Long resolvedActorId = actorId;
        String resolvedEmail = actorEmail != null && !actorEmail.isBlank()
                ? actorEmail.trim().toLowerCase()
                : "UNKNOWN";

        if (resolvedActorId == null && !"UNKNOWN".equals(resolvedEmail)) {
            resolvedActorId = appUserRepository.findByEmailIgnoreCase(resolvedEmail)
                    .map(AppUser::getId)
                    .orElse(null);
        }

        saveEvent(resolvedActorId, resolvedEmail, entityType, entityId, action, description);
    }

    @Transactional
    public void recordSystemAction(
            String entityType,
            Long entityId,
            String action,
            String description) {
        saveEvent(null, "SYSTEM", entityType, entityId, action, description);
    }

    private void saveEvent(
            Long actorId,
            String actorEmail,
            String entityType,
            Long entityId,
            String action,
            String description) {
        AuditEvent event = new AuditEvent();
        event.setActorId(actorId);
        event.setActorEmail(actorEmail);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setAction(action);
        event.setDescription(description);
        auditEventRepository.save(event);
    }
}
