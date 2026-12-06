package io.github.katarem.remhome.home.infrastructure.rest;

import io.github.katarem.remhome.home.application.GetHome;
import io.github.katarem.remhome.identity.domain.CurrentUser;
import io.github.katarem.remhome.identity.infrastructure.security.AuthenticatedUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/home")
class HomeController {

    private final GetHome getHome;

    HomeController(GetHome getHome) {
        this.getHome = getHome;
    }

    @GetMapping
    HomeResponse getHome(@AuthenticatedUser CurrentUser user) {
        return HomeResponse.of(getHome.forUser(user));
    }
}
