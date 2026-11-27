package vn.radartygia.audit.service.impl;

import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.dto.AuditEventResponse;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.entity.AuditEvent;
import vn.radartygia.audit.repository.AuditEventRepository;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.shared.web.CorrelationIdFilter;
import vn.radartygia.shared.web.PageResponse;

@Service
public class AuditServiceImpl implements AuditService {

    static final String SYSTEM_ACTOR = "system";

    private final AuditEventRepository repository;
    private final Clock clock;

    public AuditServiceImpl(AuditEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(AuditAction action, String targetType, String targetId, String targetLabel, String details) {
        recordAs(currentActor(), action, targetType, targetId, targetLabel, details);
    }

    @Override
    @Transactional
    public void recordAs(String actorUsername, AuditAction action, String targetType, String targetId,
            String targetLabel, String details) {
        repository.save(new AuditEvent(clock.instant(), actorUsername, action, targetType, targetId, targetLabel,
                details, MDC.get(CorrelationIdFilter.MDC_KEY)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditEventResponse> list(AuditAction action, Pageable pageable) {
        var page = action == null ? repository.findAll(pageable) : repository.findByAction(action, pageable);
        return PageResponse.from(page, AuditEventResponse::from);
    }

    private static String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return SYSTEM_ACTOR;
        }
        return auth.getName();
    }
}
