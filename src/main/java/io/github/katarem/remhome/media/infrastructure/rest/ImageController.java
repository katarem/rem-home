package io.github.katarem.remhome.media.infrastructure.rest;

import io.github.katarem.remhome.media.application.GetImage;
import io.github.katarem.remhome.media.domain.ImageId;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Serves stored images (icons, wallpaper and favicon). They never change (a replacement gets a new id), so browsers may
 * cache them for a year. The response is sandboxed (see {@link ImageResponses}).
 */
@RestController
@RequestMapping("/api/images")
class ImageController {

    private static final CacheControl CACHE_FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private final GetImage getImage;

    ImageController(GetImage getImage) {
        this.getImage = getImage;
    }

    @GetMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "The image bytes with their detected content type",
            content = @Content(mediaType = "image/*", schema = @Schema(type = "string", format = "binary")))
    ResponseEntity<byte[]> getImage(@PathVariable UUID id) {
        var image = getImage.byId(new ImageId(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "The image does not exist"));
        return ImageResponses.of(image, CACHE_FOREVER);
    }
}
