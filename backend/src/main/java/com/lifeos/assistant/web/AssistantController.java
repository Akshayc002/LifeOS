package com.lifeos.assistant.web;

import com.lifeos.assistant.AssistantService;
import com.lifeos.assistant.web.dto.AssistantDtos.AssistantSettingsDto;
import com.lifeos.assistant.web.dto.AssistantDtos.CreateThreadRequest;
import com.lifeos.assistant.web.dto.AssistantDtos.MessageDto;
import com.lifeos.assistant.web.dto.AssistantDtos.ProposalDto;
import com.lifeos.assistant.web.dto.AssistantDtos.SendMessageRequest;
import com.lifeos.assistant.web.dto.AssistantDtos.TestAssistantConnectionDto;
import com.lifeos.assistant.web.dto.AssistantDtos.ThreadDetailDto;
import com.lifeos.assistant.web.dto.AssistantDtos.ThreadSummaryDto;
import com.lifeos.assistant.web.dto.AssistantDtos.UpdateAssistantSettingsRequest;
import com.lifeos.identity.security.CurrentUserResolver;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API for the Personal Assistant & Voice conversation threads and approval-gated actions.
 */
@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/threads")
    public List<ThreadSummaryDto> listThreads(Authentication authentication) {
        return assistantService.listThreads(CurrentUserResolver.require(authentication).getUserId());
    }

    @PostMapping("/threads")
    @ResponseStatus(HttpStatus.CREATED)
    public ThreadSummaryDto createThread(
            Authentication authentication,
            @Valid @RequestBody(required = false) CreateThreadRequest request) {
        return assistantService.createThread(
                CurrentUserResolver.require(authentication).getUserId(),
                request != null ? request.title() : null
        );
    }

    @GetMapping("/threads/{threadId}")
    public ThreadDetailDto getThread(Authentication authentication, @PathVariable UUID threadId) {
        return assistantService.getThread(CurrentUserResolver.require(authentication).getUserId(), threadId);
    }

    @DeleteMapping("/threads/{threadId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteThread(Authentication authentication, @PathVariable UUID threadId) {
        assistantService.deleteThread(CurrentUserResolver.require(authentication).getUserId(), threadId);
    }

    @PostMapping("/threads/{threadId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto sendMessage(
            Authentication authentication,
            @PathVariable UUID threadId,
            @Valid @RequestBody SendMessageRequest request) {
        return assistantService.sendMessage(
                CurrentUserResolver.require(authentication).getUserId(),
                threadId,
                request.content(),
                request.inputMode()
        );
    }

    @PostMapping("/proposals/{proposalId}/approve")
    public ProposalDto approveProposal(Authentication authentication, @PathVariable UUID proposalId) {
        return assistantService.approveProposal(CurrentUserResolver.require(authentication).getUserId(), proposalId);
    }

    @PostMapping("/proposals/{proposalId}/reject")
    public ProposalDto rejectProposal(Authentication authentication, @PathVariable UUID proposalId) {
        return assistantService.rejectProposal(CurrentUserResolver.require(authentication).getUserId(), proposalId);
    }

    @GetMapping("/settings")
    public AssistantSettingsDto getSettings(Authentication authentication) {
        return assistantService.getSettings(CurrentUserResolver.require(authentication).getUserId());
    }

    @PutMapping("/settings")
    public AssistantSettingsDto updateSettings(
            Authentication authentication,
            @Valid @RequestBody UpdateAssistantSettingsRequest request) {
        return assistantService.updateSettings(CurrentUserResolver.require(authentication).getUserId(), request);
    }

    @PostMapping("/settings/test")
    public TestAssistantConnectionDto testSettings(Authentication authentication) {
        return assistantService.testSettings(CurrentUserResolver.require(authentication).getUserId());
    }
}
