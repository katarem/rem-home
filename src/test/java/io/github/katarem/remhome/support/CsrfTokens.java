package io.github.katarem.remhome.support;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Sends a CSRF token the way the SPA does: the {@code XSRF-TOKEN} cookie echoed in the {@code X-XSRF-TOKEN} header.
 *
 * <p>Spring Security's {@code SecurityMockMvcRequestPostProcessors.csrf()} is not used on purpose: it replaces the
 * token repository of the shared application context with a session-based one, which would leak into other tests.
 */
public final class CsrfTokens {

    private CsrfTokens() {}

    public static RequestPostProcessor csrf() {
        return request -> {
            var token = UUID.randomUUID().toString();
            var cookies = new ArrayList<Cookie>();
            if (request.getCookies() != null) {
                cookies.addAll(Arrays.asList(request.getCookies()));
            }
            cookies.add(new Cookie("XSRF-TOKEN", token));
            request.setCookies(cookies.toArray(Cookie[]::new));
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }
}
