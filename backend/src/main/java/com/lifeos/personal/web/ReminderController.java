package com.lifeos.personal.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.personal.ReminderService;
import com.lifeos.personal.domain.ReminderStatus;
import com.lifeos.personal.web.dto.CreateReminderRequest;
import com.lifeos.personal.web.dto.ReminderActionResultDto;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.personal.web.dto.UpdateReminderRequest;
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
 * REST API for Personal Life reminders.
 */
@RestController
@RequestMapping("/api/v1/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping
    public List<ReminderDto> list(
            Authentication authentication,
            @RequestParam(required = false) ReminderStatus status) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return reminderService.list(user.getUserId(), status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReminderDto create(
            Authentication authentication,
            @Valid @RequestBody CreateReminderRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return reminderService.create(user.getUserId(), request);
    }

    @PatchMapping("/{id}")
    public ReminderActionResultDto update(
            Authentication authentication,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateReminderRequest request) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return reminderService.update(user.getUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @PathVariable UUID id) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        reminderService.delete(user.getUserId(), id);
    }
}
