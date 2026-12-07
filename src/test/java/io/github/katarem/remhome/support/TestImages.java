package io.github.katarem.remhome.support;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.springframework.mock.web.MockMultipartFile;

/** Small real images and invalid files for upload tests. */
public final class TestImages {

    /** A 1x1 transparent PNG. */
    public static final byte[] PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    /** A 1x1 GIF. */
    public static final byte[] GIF =
            Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7");

    /** A minimal ICO: header with one 16x16 image entry. */
    public static final byte[] ICO = {0, 0, 1, 0, 1, 0, 16, 16, 0, 0, 1, 0, 32, 0, 0, 0, 0, 0, 22, 0, 0, 0};

    public static final byte[] SVG = """
            <?xml version="1.0" encoding="UTF-8"?>
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1 1"><rect width="1" height="1"/></svg>
            """.getBytes(StandardCharsets.UTF_8);

    public static final byte[] TEXT = "just some notes\n".getBytes(StandardCharsets.UTF_8);

    private TestImages() {}

    /** A PNG (valid signature) of exactly {@code size} bytes. */
    public static byte[] pngOfSize(int size) {
        var content = Arrays.copyOf(PNG, size);
        Arrays.fill(content, PNG.length, size, (byte) 0);
        return content;
    }

    public static MockMultipartFile file(String fileName, byte[] content) {
        return new MockMultipartFile("file", fileName, "application/octet-stream", content);
    }
}
