package com.lifeos.projects.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.projects.IdeaService;
import com.lifeos.projects.domain.IdeaStatus;
import com.lifeos.projects.web.dto.ConvertIdeaToProjectRequest;
import com.lifeos.projects.web.dto.CreateIdeaRequest;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.UpdateIdeaRequest;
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
 * REST API for Ideas Backlog, Triage, and Inbox/Project Conversions.
 */
@RestController
@RequestMapping("/api/v1/ideas")
public class IdeaController {

    private final IdeaService ideaService;

    public IdeaController(IdeaService ideaService) {
        this.ideaService = ideaService;
    }

    @GetMapping
    public PageDto<IdeaDto> list(
            Authentication authentication,
            @RequestParam(required = false) IdeaStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return ideaService.list(user.getUserId(), status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IdeaDto create(
            Authentication authentication,
            @Valid @RequestBody CreateIdeaRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return ideaService.create(user.getUserId(), request);
    }

    @PatchMapping("/{id}")
    public IdeaDto update(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateIdeaRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return ideaService.update(user.getUserId(), id, request);
    }

    @PostMapping("/from-inbox/{inboxItemId}")
    @ResponseStatus(HttpStatus.CREATED)
    public IdeaDto convertFromInbox(
            Authentication authentication,
            @PathVariable UUID inboxItemId) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return ideaService.convertFromInbox(user.getUserId(), inboxItemId);
    }

    @PostMapping("/{id}/convert-to-project")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectSummaryDto convertToProject(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) ConvertIdeaToProjectRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return ideaService.convertToProject(user.getUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        ideaService.delete(user.getUserId(), id);
    }
}
