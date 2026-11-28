package com.lifeos.capture.web;

import com.lifeos.capture.CaptureService;
import com.lifeos.capture.domain.CaptureType;
import com.lifeos.capture.domain.InboxStatus;
import com.lifeos.capture.web.dto.CreateInboxItemRequest;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.InboxSummaryDto;
import com.lifeos.capture.web.dto.UpdateInboxItemRequest;
import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.shared.web.PageDto;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API for Universal Capture Inbox items.
 */
@RestController
@RequestMapping("/api/v1/capture/inbox")
public class CaptureController {

    private final CaptureService captureService;

    public CaptureController(CaptureService captureService) {
        this.captureService = captureService;
    }

    @GetMapping
    public PageDto<InboxItemDto> list(
            Authentication authentication,
            @RequestParam(required = false) InboxStatus status,
            @RequestParam(required = false) CaptureType captureType,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return captureService.list(user.getUserId(), status, captureType, tag, page, size);
    }

    @GetMapping("/summary")
    public InboxSummaryDto summary(Authentication authentication) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return captureService.summary(user.getUserId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InboxItemDto capture(
            Authentication authentication,
            @Valid @RequestBody CreateInboxItemRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return captureService.capture(user.getUserId(), request);
    }

    @PatchMapping("/{id}")
    public InboxItemDto update(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateInboxItemRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return captureService.update(user.getUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        captureService.delete(user.getUserId(), id);
    }
}
