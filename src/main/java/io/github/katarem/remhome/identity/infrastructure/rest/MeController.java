package io.github.katarem.remhome.identity.infrastructure.rest;

import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.domain.GroupName;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import io.github.katarem.remhome.identity.infrastructure.security.AuthenticatedUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
class MeController {

    private final GroupName adminGroup;
    private final String accountUrl;

    MeController(RemHomeProperties properties) {
        this.adminGroup = properties.adminGroupName();
        this.accountUrl = properties.accountUrl();
    }

    @GetMapping
    MeResponse me(@AuthenticatedUser CurrentUser user) {
        return MeResponse.of(user, user.isMemberOf(adminGroup), accountUrl);
    }
}
