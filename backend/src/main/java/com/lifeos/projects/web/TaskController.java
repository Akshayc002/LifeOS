package com.lifeos.projects.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.projects.TaskService;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.CreateTaskRequest;
import com.lifeos.projects.web.dto.TaskDto;
import com.lifeos.projects.web.dto.UpdateTaskRequest;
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
 * REST API for Tasks and Inbox-to-Task conversion.
 */
@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public List<TaskDto> list(
            Authentication authentication,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) TaskStatus status) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return taskService.list(user.getUserId(), projectId, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto create(
            Authentication authentication,
            @Valid @RequestBody CreateTaskRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return taskService.create(user.getUserId(), request);
    }

    @PostMapping("/from-inbox/{inboxItemId}")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto convertFromInbox(
            Authentication authentication,
            @PathVariable UUID inboxItemId) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return taskService.convertFromInbox(user.getUserId(), inboxItemId);
    }

    @PatchMapping("/{id}")
    public TaskDto update(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTaskRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return taskService.update(user.getUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        taskService.delete(user.getUserId(), id);
    }
}
