package io.github.katarem.remhome.media.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * The image formats rem-home stores. The type is always detected from the content itself (magic bytes), never trusted
 * from a file name or a {@code Content-Type} header.
 */
public enum ImageContentType {
    PNG("image/png"),
    JPEG("image/jpeg"),
    GIF("image/gif"),
    WEBP("image/webp"),
    SVG("image/svg+xml"),
    ICO("image/x-icon");

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] GIF87A_SIGNATURE = ascii("GIF87a");
    private static final byte[] GIF89A_SIGNATURE = ascii("GIF89a");
    private static final byte[] RIFF_SIGNATURE = ascii("RIFF");
    private static final byte[] WEBP_SIGNATURE = ascii("WEBP");
    private static final byte[] ICO_SIGNATURE = {0, 0, 1, 0};
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    /** SVG prologs (XML declaration, comments, doctype) are short; the root element must appear early. */
    private static final int SVG_PROLOG_LIMIT = 4096;

    private final String mediaType;

    ImageContentType(String mediaType) {
        this.mediaType = mediaType;
    }

    public String mediaType() {
        return mediaType;
    }

    public static Optional<ImageContentType> fromMediaType(String mediaType) {
        return Arrays.stream(values())
                .filter(type -> type.mediaType.equals(mediaType))
                .findFirst();
    }

    /** Detects the format from the first bytes; empty when the content is not one of the supported images. */
    public static Optional<ImageContentType> detect(byte[] content) {
        if (startsWith(content, PNG_SIGNATURE)) {
            return Optional.of(PNG);
        }
        if (startsWith(content, JPEG_SIGNATURE)) {
            return Optional.of(JPEG);
        }
        if (startsWith(content, GIF87A_SIGNATURE) || startsWith(content, GIF89A_SIGNATURE)) {
            return Optional.of(GIF);
        }
        if (content.length >= 12 && startsWith(content, RIFF_SIGNATURE) && regionMatches(content, 8, WEBP_SIGNATURE)) {
            return Optional.of(WEBP);
        }
        if (isIco(content)) {
            return Optional.of(ICO);
        }
        if (isSvg(content)) {
            return Optional.of(SVG);
        }
        return Optional.empty();
    }

    /** ICONDIR header: reserved 0, type 1 (icon) and at least one image. */
    private static boolean isIco(byte[] content) {
        return content.length >= 6 && startsWith(content, ICO_SIGNATURE) && (content[4] != 0 || content[5] != 0);
    }

    /**
     * An SVG document is text whose root element is {@code <svg>}, optionally preceded by an XML declaration,
     * processing instructions, comments and a doctype. HTML or any other text is rejected.
     */
    private static boolean isSvg(byte[] content) {
        var offset = startsWith(content, UTF8_BOM) ? UTF8_BOM.length : 0;
        var length = Math.min(content.length - offset, SVG_PROLOG_LIMIT);
        var text = new String(content, offset, length, StandardCharsets.UTF_8);
        var position = 0;
        while (true) {
            position = skipWhitespace(text, position);
            if (text.startsWith("<?", position)) {
                position = endOf(text, "?>", position);
            } else if (text.startsWith("<!--", position)) {
                position = endOf(text, "-->", position);
            } else if (text.startsWith("<!DOCTYPE", position)) {
                position = endOf(text, ">", position);
            } else {
                return isSvgRootElement(text, position);
            }
            if (position < 0) {
                return false;
            }
        }
    }

    private static boolean isSvgRootElement(String text, int position) {
        if (!text.startsWith("<svg", position)) {
            return false;
        }
        var next = position + "<svg".length();
        if (next >= text.length()) {
            return false;
        }
        var character = text.charAt(next);
        return Character.isWhitespace(character) || character == '>' || character == '/';
    }

    private static int skipWhitespace(String text, int position) {
        var current = position;
        while (current < text.length() && Character.isWhitespace(text.charAt(current))) {
            current++;
        }
        return current;
    }

    private static int endOf(String text, String terminator, int from) {
        var index = text.indexOf(terminator, from);
        return index < 0 ? -1 : index + terminator.length();
    }

    private static boolean startsWith(byte[] content, byte[] signature) {
        return regionMatches(content, 0, signature);
    }

    private static boolean regionMatches(byte[] content, int offset, byte[] expected) {
        if (content.length < offset + expected.length) {
            return false;
        }
        return Arrays.equals(content, offset, offset + expected.length, expected, 0, expected.length);
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }
}
