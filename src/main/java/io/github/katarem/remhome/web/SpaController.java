package io.github.katarem.remhome.web;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.util.HtmlUtils;

/**
 * Serves the single page application for every client-side route (so deep links survive a reload). The base path
 * placeholder of {@code index.html} is replaced with the context path of the request, which also includes a trusted
 * {@code X-Forwarded-Prefix}, so the same build works at the root or under any sub-path.
 */
@Controller
class SpaController {

    static final String BASE_PATH_PLACEHOLDER = "__REM_HOME_BASE_PATH__";

    private final Resource indexHtml;
    private volatile String indexTemplate;

    SpaController(SpaResources spaResources) {
        this.indexHtml = spaResources.indexHtml();
    }

    @GetMapping(
            path = {"/", "/index.html", "/admin", "/admin/**"},
            produces = MediaType.TEXT_HTML_VALUE)
    ResponseEntity<String> index(HttpServletRequest request) {
        var basePath = HtmlUtils.htmlEscape(request.getContextPath() + "/");
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body(indexTemplate().replace(BASE_PATH_PLACEHOLDER, basePath));
    }

    private String indexTemplate() {
        var template = indexTemplate;
        if (template == null) {
            template = read(indexHtml);
            indexTemplate = template;
        }
        return template;
    }

    private static String read(Resource resource) {
        try (var content = resource.getInputStream()) {
            return StreamUtils.copyToString(content, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot read the SPA entry point " + resource, exception);
        }
    }
}
