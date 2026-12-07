package io.github.katarem.remhome.settings.infrastructure.rest;

import io.github.katarem.remhome.media.infrastructure.rest.ImageResponses;
import io.github.katarem.remhome.settings.application.GetFavicon;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the configured favicon at a stable URL ({@code favicon}, relative to the SPA's {@code <base href>}), so
 * {@code index.html} can declare it before any script runs. Unlike {@code api/images/<id>}, the content behind this URL
 * changes, so browsers must revalidate it (cheaply, thanks to the entity tag). A plain {@code @Controller}, as the SPA
 * one, keeps it out of the API contract.
 */
@Controller
class FaviconController {

    private static final CacheControl REVALIDATE = CacheControl.noCache().cachePrivate();

    private final GetFavicon getFavicon;

    FaviconController(GetFavicon getFavicon) {
        this.getFavicon = getFavicon;
    }

    @GetMapping("/favicon")
    ResponseEntity<byte[]> favicon() {
        return getFavicon
                .current()
                .map(image -> ImageResponses.of(image, REVALIDATE))
                .orElseGet(() -> ResponseEntity.notFound()
                        .cacheControl(CacheControl.noCache())
                        .build());
    }
}
