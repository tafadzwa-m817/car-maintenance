package zw.co.clins.dto;

import zw.co.clins.entity.AuditLog;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        Long actorUserId,
        String actorUsername,
        String action,
        String entityType,
        Long entityId,
        String detail,
        Instant createdAt) {

    public static AuditLogResponse from(AuditLog a) {
        return new AuditLogResponse(a.getId(), a.getActorUserId(), a.getActorUsername(),
                a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetail(), a.getCreatedAt());
    }
}
