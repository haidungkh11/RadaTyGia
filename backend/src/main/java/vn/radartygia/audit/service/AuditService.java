package vn.radartygia.audit.service;

import org.springframework.data.domain.Pageable;
import vn.radartygia.audit.dto.AuditEventResponse;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.shared.web.PageResponse;

public interface AuditService {

    /**
     * Records an action by the current authenticated user (or {@code system} when there is none) inside the
     * caller's transaction, so the audit row commits or rolls back together with the change.
     */
    void record(AuditAction action, String targetType, String targetId, String targetLabel, String details);

    /** Same as {@link #record} with an explicit actor (e.g. self-registration before authentication). */
    void recordAs(String actorUsername, AuditAction action, String targetType, String targetId, String targetLabel,
            String details);

    PageResponse<AuditEventResponse> list(AuditAction action, Pageable pageable);
}
