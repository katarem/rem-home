package io.github.katarem.remhome.identity.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.util.UrlUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers {@code 200 {"redirectUrl": "..."}} instead of a {@code 302}. The SPA logs out with {@code fetch}, which
 * cannot follow a cross-origin redirect to the identity provider, so it navigates to the returned URL itself.
 */
final class JsonRedirectStrategy implements RedirectStrategy {

    private final JsonMapper jsonMapper;

    JsonRedirectStrategy(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void sendRedirect(HttpServletRequest request, HttpServletResponse response, String url) throws IOException {
        var redirectUrl = UrlUtils.isAbsoluteUrl(url) ? url : request.getContextPath() + url;
        response.setStatus(HttpStatus.OK.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(jsonMapper.writeValueAsString(Map.of("redirectUrl", redirectUrl)));
    }
}
