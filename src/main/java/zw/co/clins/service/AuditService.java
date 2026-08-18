package zw.co.clins.service;

import zw.co.clins.dto.AuditLogResponse;
import zw.co.clins.dto.PageResponse;
import zw.co.clins.entity.AuditLog;
import zw.co.clins.repository.AuditLogRepository;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Writes the append-only audit trail. Call {@link #record} at the point a change
 * is committed, inside the same transaction, so an audit row exists exactly when
 * the change does.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Records a change. Never throws: a failure to audit must not roll back the
     * business operation that succeeded, but it is logged at WARN.
     */
    @Transactional
    public void record(String action, String entityType, Long entityId, String detail) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setDetail(truncate(detail));

            UserPrincipal principal = SecurityUtils.currentPrincipalOrNull();
            if (principal != null) {
                entry.setActorUserId(principal.getId());
                entry.setActorUsername(principal.getUsername());
            } else {
                entry.setActorUsername("system");
            }

            auditLogRepository.save(entry);
        } catch (RuntimeException ex) {
            log.warn("Failed to write audit entry {} on {}#{}", action, entityType, entityId, ex);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String entityType, Long actorUserId, String action,
                                                 Instant from, Instant to, int page, int size) {
        Page<AuditLog> result = auditLogRepository.search(
                blankToNull(entityType), actorUserId, blankToNull(action), from, to,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return PageResponse.of(result, AuditLogResponse::from);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> forEntity(String entityType, Long entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId)
                .stream().map(AuditLogResponse::from).toList();
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 2000 ? value : value.substring(0, 1997) + "...";
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
