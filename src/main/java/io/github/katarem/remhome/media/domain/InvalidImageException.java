package io.github.katarem.remhome.media.domain;

/** The content is not an image of a supported format (PNG, JPEG, GIF, WebP, SVG or ICO). */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException() {
        super("The file is not a supported image (PNG, JPEG, GIF, WebP, SVG or ICO)");
    }
}
