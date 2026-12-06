package io.github.katarem.remhome.media.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.TestImages;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ImageContentTypeTest {

    @Test
    void should_detect_png_when_content_starts_with_png_signature() {
        assertThat(ImageContentType.detect(TestImages.PNG)).contains(ImageContentType.PNG);
    }

    @Test
    void should_detect_jpeg_when_content_starts_with_soi_marker() {
        // given
        var jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};

        // when / then
        assertThat(ImageContentType.detect(jpeg)).contains(ImageContentType.JPEG);
    }

    @Test
    void should_detect_gif_when_content_starts_with_gif89a() {
        assertThat(ImageContentType.detect(TestImages.GIF)).contains(ImageContentType.GIF);
    }

    @Test
    void should_detect_webp_when_riff_container_has_webp_form_type() {
        // given
        var webp = "RIFF$\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

        // when / then
        assertThat(ImageContentType.detect(webp)).contains(ImageContentType.WEBP);
    }

    @Test
    void should_reject_riff_container_when_it_is_not_webp() {
        // given
        var wave = "RIFF$\0\0\0WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1);

        // when / then
        assertThat(ImageContentType.detect(wave)).isEmpty();
    }

    @Test
    void should_detect_ico_when_header_declares_at_least_one_icon() {
        // given
        var ico = Base64.getDecoder().decode("AAABAAEAEBAAAAEAIABoBAAAFgAAAA==");

        // when / then
        assertThat(ImageContentType.detect(ico)).contains(ImageContentType.ICO);
    }

    @Test
    void should_reject_ico_header_when_it_declares_no_icon() {
        assertThat(ImageContentType.detect(new byte[] {0, 0, 1, 0, 0, 0})).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>",
                "  \n<svg>",
                "<?xml version=\"1.0\"?>\n<!-- logo -->\n<!DOCTYPE svg PUBLIC \"-//W3C//DTD SVG 1.1//EN\" "
                        + "\"http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd\">\n<svg/>",
                "﻿<svg width=\"1\"/>"
            })
    void should_detect_svg_when_root_element_is_svg(String document) {
        assertThat(ImageContentType.detect(document.getBytes(StandardCharsets.UTF_8)))
                .contains(ImageContentType.SVG);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "just some notes",
                "<!doctype html><html><body><svg></svg></body></html>",
                "<html><svg></svg></html>",
                "<svgfoo>",
                "<svg",
                "<!-- never closed <svg>",
                "{\"svg\": true}",
                ""
            })
    void should_reject_text_when_it_is_not_an_svg_document(String document) {
        assertThat(ImageContentType.detect(document.getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
    }

    @Test
    void should_reject_content_when_it_is_shorter_than_any_signature() {
        assertThat(ImageContentType.detect(new byte[] {(byte) 0x89, 'P'})).isEmpty();
    }

    @Test
    void should_resolve_type_from_media_type_when_it_is_supported() {
        assertThat(ImageContentType.fromMediaType("image/svg+xml")).contains(ImageContentType.SVG);
        assertThat(ImageContentType.fromMediaType("text/html")).isEmpty();
    }
}
