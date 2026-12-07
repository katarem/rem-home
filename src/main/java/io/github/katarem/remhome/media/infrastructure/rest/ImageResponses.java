package io.github.katarem.remhome.media.infrastructure.rest;

import io.github.katarem.remhome.media.domain.Image;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * HTTP responses carrying a stored image: detected content type, the given cache policy, its SHA-256 as entity tag (so
 * a matching {@code If-None-Match} gets a 304) and a sandboxing Content-Security-Policy, because an SVG opened directly
 * could otherwise run scripts on this origin.
 */
public final class ImageResponses {

    static final String CONTENT_SECURITY_POLICY_HEADER = "Content-Security-Policy";
    static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; sandbox";

    private ImageResponses() {}

    public static ResponseEntity<byte[]> of(Image image, CacheControl cacheControl) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType().mediaType()))
                .cacheControl(cacheControl)
                .eTag(image.sha256())
                .header(CONTENT_SECURITY_POLICY_HEADER, CONTENT_SECURITY_POLICY)
                .body(image.content());
    }
}
