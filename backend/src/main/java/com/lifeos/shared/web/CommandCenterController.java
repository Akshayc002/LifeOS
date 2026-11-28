package com.lifeos.shared.web;

import com.lifeos.identity.security.CurrentUserResolver;
import com.lifeos.identity.security.LifeosUserDetails;
import com.lifeos.shared.web.dto.CommandCenterDto;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the daily Command Center aggregation endpoint.
 */
@RestController
@RequestMapping("/api/v1/command-center")
public class CommandCenterController {

    private final CommandCenterService commandCenterService;

    public CommandCenterController(CommandCenterService commandCenterService) {
        this.commandCenterService = commandCenterService;
    }

    @GetMapping
    public CommandCenterDto overview(Authentication authentication) {
        LifeosUserDetails user = CurrentUserResolver.require(authentication);
        return commandCenterService.getOverview(user.getUserId());
    }
}
