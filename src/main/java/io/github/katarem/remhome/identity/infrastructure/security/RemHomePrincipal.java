package io.github.katarem.remhome.identity.infrastructure.security;

import io.github.katarem.remhome.identity.domain.CurrentUser;

/** Principal of every authenticated rem-home request, whatever the authentication mode. */
public interface RemHomePrincipal {

    CurrentUser toCurrentUser();
}
