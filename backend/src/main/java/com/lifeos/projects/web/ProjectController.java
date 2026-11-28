package com.lifeos.projects.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.projects.ProjectService;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.web.dto.CreateMilestoneRequest;
import com.lifeos.projects.web.dto.CreateProjectNoteRequest;
import com.lifeos.projects.web.dto.CreateProjectRequest;
import com.lifeos.projects.web.dto.MilestoneDto;
import com.lifeos.projects.web.dto.ProjectDetailDto;
import com.lifeos.projects.web.dto.ProjectNoteDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.UpdateMilestoneRequest;
import com.lifeos.projects.web.dto.UpdateProjectNoteRequest;
import com.lifeos.projects.web.dto.UpdateProjectRequest;
import jakarta.validation.Valid;
import java.util.List;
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
 * REST API for Projects, Milestones, and Project Notes.
 */
@RestController
@RequestMapping("/api/v1")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping("/projects")
    public List<ProjectSummaryDto> list(
            Authentication authentication,
            @RequestParam(required = false) ProjectStatus status) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.listProjects(user.getUserId(), status);
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectSummaryDto create(
            Authentication authentication,
            @Valid @RequestBody CreateProjectRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.createProject(user.getUserId(), request);
    }

    @GetMapping("/projects/{id}")
    public ProjectDetailDto detail(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.getDetail(user.getUserId(), id);
    }

    @PatchMapping("/projects/{id}")
    public ProjectSummaryDto update(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProjectRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.updateProject(user.getUserId(), id, request);
    }

    @DeleteMapping("/projects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        projectService.deleteProject(user.getUserId(), id);
    }

    @PostMapping("/projects/{projectId}/milestones")
    @ResponseStatus(HttpStatus.CREATED)
    public MilestoneDto createMilestone(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateMilestoneRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.createMilestone(user.getUserId(), projectId, request);
    }

    @PatchMapping("/milestones/{milestoneId}")
    public MilestoneDto updateMilestone(
            Authentication authentication,
            @PathVariable UUID milestoneId,
            @Valid @RequestBody UpdateMilestoneRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.updateMilestone(user.getUserId(), milestoneId, request);
    }

    @DeleteMapping("/milestones/{milestoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMilestone(
            Authentication authentication,
            @PathVariable UUID milestoneId) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        projectService.deleteMilestone(user.getUserId(), milestoneId);
    }

    @PostMapping("/projects/{projectId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectNoteDto createNote(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateProjectNoteRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.createNote(user.getUserId(), projectId, request);
    }

    @PatchMapping("/project-notes/{noteId}")
    public ProjectNoteDto updateNote(
            Authentication authentication,
            @PathVariable UUID noteId,
            @Valid @RequestBody UpdateProjectNoteRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return projectService.updateNote(user.getUserId(), noteId, request);
    }

    @DeleteMapping("/project-notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(
            Authentication authentication,
            @PathVariable UUID noteId) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        projectService.deleteNote(user.getUserId(), noteId);
    }
}
