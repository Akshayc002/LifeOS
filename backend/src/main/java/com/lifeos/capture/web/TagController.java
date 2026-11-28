package com.lifeos.capture.web;

import com.lifeos.capture.TagService;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lists tags owned by the authenticated user.
 */
@RestController
@RequestMapping("/api/v1/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    public List<TagDto> list(Authentication authentication) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return tagService.listTags(user.getUserId());
    }
}
