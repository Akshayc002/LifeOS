package com.lifeos.knowledge.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.knowledge.KnowledgeService;
import com.lifeos.knowledge.domain.ExtractionStatus;
import com.lifeos.knowledge.domain.KnowledgeItemType;
import com.lifeos.knowledge.domain.KnowledgeLinkTargetType;
import com.lifeos.knowledge.web.dto.ConvertInboxToKnowledgeRequest;
import com.lifeos.knowledge.web.dto.CreateCollectionRequest;
import com.lifeos.knowledge.web.dto.CreateKnowledgeItemRequest;
import com.lifeos.knowledge.web.dto.CreateKnowledgeLinkRequest;
import com.lifeos.knowledge.web.dto.KnowledgeCollectionDto;
import com.lifeos.knowledge.web.dto.KnowledgeDetailDto;
import com.lifeos.knowledge.web.dto.KnowledgeItemDto;
import com.lifeos.knowledge.web.dto.KnowledgeLinkDto;
import com.lifeos.knowledge.web.dto.UpdateKnowledgeItemRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;

/**
 * REST API for Knowledge Hub collections, items, document uploads/downloads, and backlinks.
 */
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @GetMapping("/collections")
    public List<KnowledgeCollectionDto> listCollections(Authentication authentication) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.listCollections(user.getUserId());
    }

    @PostMapping("/collections")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeCollectionDto createCollection(
            Authentication authentication,
            @Valid @RequestBody CreateCollectionRequest request) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.createCollection(user.getUserId(), request);
    }

    @DeleteMapping("/collections/{collectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCollection(
            Authentication authentication,
            @PathVariable UUID collectionId) {
        var user = CurrentUserResolver.require(authentication);
        knowledgeService.deleteCollection(user.getUserId(), collectionId);
    }

    @GetMapping("/items")
    public List<KnowledgeItemDto> listItems(
            Authentication authentication,
            @RequestParam(required = false) UUID collectionId,
            @RequestParam(required = false) KnowledgeItemType itemType,
            @RequestParam(required = false) ExtractionStatus extractionStatus,
            @RequestParam(required = false) String tag) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.listItems(user.getUserId(), collectionId, itemType, extractionStatus, tag);
    }

    @GetMapping("/items/{itemId}")
    public KnowledgeDetailDto getDetail(
            Authentication authentication,
            @PathVariable UUID itemId) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.getDetail(user.getUserId(), itemId);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeItemDto createItem(
            Authentication authentication,
            @Valid @RequestBody CreateKnowledgeItemRequest request) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.createItem(user.getUserId(), request);
    }

    @PostMapping(value = "/items/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeItemDto uploadDocument(
            Authentication authentication,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID collectionId,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String contentMd,
            @RequestParam(required = false) List<String> tags) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.uploadDocument(
                user.getUserId(), file, collectionId, title, description, contentMd, tags);
    }

    @GetMapping("/items/{itemId}/file")
    public ResponseEntity<InputStreamResource> downloadFile(
            Authentication authentication,
            @PathVariable UUID itemId) {
        var user = CurrentUserResolver.require(authentication);
        var download = knowledgeService.downloadItemFile(user.getUserId(), itemId);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(download.metadata().getDetectedContentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(download.metadata().getOriginalFilename()).build());
        headers.setContentType(mediaType);
        headers.setContentLength(download.metadata().getSizeBytes());
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(new InputStreamResource(download.stream()));
    }

    @PatchMapping("/items/{itemId}")
    public KnowledgeItemDto updateItem(
            Authentication authentication,
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateKnowledgeItemRequest request) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.updateItem(user.getUserId(), itemId, request);
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            Authentication authentication,
            @PathVariable UUID itemId) {
        var user = CurrentUserResolver.require(authentication);
        knowledgeService.deleteItem(user.getUserId(), itemId);
    }

    @PostMapping("/items/from-inbox/{inboxItemId}")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeItemDto convertFromInbox(
            Authentication authentication,
            @PathVariable UUID inboxItemId,
            @RequestBody(required = false) ConvertInboxToKnowledgeRequest request) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.convertFromInbox(user.getUserId(), inboxItemId, request);
    }

    @PostMapping("/items/{itemId}/links")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeLinkDto addLink(
            Authentication authentication,
            @PathVariable UUID itemId,
            @Valid @RequestBody CreateKnowledgeLinkRequest request) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.addLink(user.getUserId(), itemId, request);
    }

    @DeleteMapping("/items/{itemId}/links/{linkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeLink(
            Authentication authentication,
            @PathVariable UUID itemId,
            @PathVariable UUID linkId) {
        var user = CurrentUserResolver.require(authentication);
        knowledgeService.removeLink(user.getUserId(), itemId, linkId);
    }

    @GetMapping("/backlinks")
    public List<KnowledgeLinkDto> getBacklinksForTarget(
            Authentication authentication,
            @RequestParam KnowledgeLinkTargetType targetType,
            @RequestParam UUID targetId) {
        var user = CurrentUserResolver.require(authentication);
        return knowledgeService.listBacklinksForTarget(user.getUserId(), targetType, targetId);
    }
}
