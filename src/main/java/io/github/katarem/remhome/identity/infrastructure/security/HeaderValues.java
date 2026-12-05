package io.github.katarem.remhome.identity.infrastructure.security;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Decoding of identity header values sent by forward-auth proxies. */
final class HeaderValues {

    private HeaderValues() {}

    /**
     * Servlet containers read header bytes as ISO-8859-1, while proxies such as Authelia send UTF-8 (for example a
     * display name with accents). Re-decodes the value as UTF-8 when its bytes are valid UTF-8; otherwise keeps it.
     */
    static String decode(String value) {
        if (value == null || value.chars().allMatch(character -> character < 0x80)) {
            return value;
        }
        if (value.chars().anyMatch(character -> character > 0xFF)) {
            return value;
        }
        var bytes = value.getBytes(StandardCharsets.ISO_8859_1);
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException notUtf8) {
            return value;
        }
    }
}
