package com.lifeos.audit;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.shared.web.PageDto;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes read-only audit history for the authenticated user.
 */
@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public PageDto<AuditEventDto> listAuditEvents(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        int boundedPage = Math.max(page, 0);
        return PageDto.from(auditService.listForUser(user.getUserId(), PageRequest.of(boundedPage, boundedSize)));
    }
}
