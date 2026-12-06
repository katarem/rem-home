package io.github.katarem.remhome.media.domain;

/** The image exceeds the size allowed for its use (for example 1 MB for an icon). */
public class ImageTooLargeException extends RuntimeException {

    private final long maxBytes;

    public ImageTooLargeException(long maxBytes) {
        super("The image must not be larger than " + maxBytes + " bytes");
        this.maxBytes = maxBytes;
    }

    public long maxBytes() {
        return maxBytes;
    }
}
