package vn.radartygia.audit.dto;

import java.time.Instant;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.entity.AuditEvent;

public record AuditEventResponse(Long id, Instant occurredAt, String actorUsername, AuditAction action,
        String actionLabel, String targetType, String targetId, String targetLabel, String details,
        String correlationId) {

    public static AuditEventResponse from(AuditEvent e) {
        return new AuditEventResponse(e.getId(), e.getOccurredAt(), e.getActorUsername(), e.getAction(),
                e.getAction().label(), e.getTargetType(), e.getTargetId(), e.getTargetLabel(), e.getDetails(),
                e.getCorrelationId());
    }
}
