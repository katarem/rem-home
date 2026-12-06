package io.github.katarem.remhome.media.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.katarem.remhome.support.TestImages;
import org.junit.jupiter.api.Test;

class ImageTest {

    @Test
    void should_detect_type_and_hash_content_when_image_is_created() {
        // when
        var image = Image.create(TestImages.PNG, Image.MAX_ICON_BYTES);

        // then
        assertThat(image.contentType()).isEqualTo(ImageContentType.PNG);
        assertThat(image.content()).isEqualTo(TestImages.PNG);
        assertThat(image.sizeBytes()).isEqualTo(TestImages.PNG.length);
        assertThat(image.sha256()).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void should_give_same_hash_when_content_is_the_same() {
        // when
        var first = Image.create(TestImages.PNG, Image.MAX_ICON_BYTES);
        var second = Image.create(TestImages.PNG, Image.MAX_ICON_BYTES);

        // then
        assertThat(first.id()).isNotEqualTo(second.id());
        assertThat(first.sha256()).isEqualTo(second.sha256());
    }

    @Test
    void should_accept_image_when_size_is_exactly_the_limit() {
        // when
        var image = Image.create(TestImages.pngOfSize((int) Image.MAX_ICON_BYTES), Image.MAX_ICON_BYTES);

        // then
        assertThat(image.sizeBytes()).isEqualTo((int) Image.MAX_ICON_BYTES);
    }

    @Test
    void should_reject_image_when_it_exceeds_the_limit() {
        // given
        var content = TestImages.pngOfSize((int) Image.MAX_ICON_BYTES + 1);

        // when / then
        assertThatThrownBy(() -> Image.create(content, Image.MAX_ICON_BYTES))
                .isInstanceOfSatisfying(
                        ImageTooLargeException.class,
                        exception -> assertThat(exception.maxBytes()).isEqualTo(Image.MAX_ICON_BYTES));
    }

    @Test
    void should_reject_content_when_it_is_not_a_supported_image() {
        assertThatThrownBy(() -> Image.create(TestImages.TEXT, Image.MAX_ICON_BYTES))
                .isInstanceOf(InvalidImageException.class);
    }

    @Test
    void should_reject_content_when_it_is_empty() {
        assertThatThrownBy(() -> Image.create(new byte[0], Image.MAX_ICON_BYTES))
                .isInstanceOf(InvalidImageException.class);
    }

    @Test
    void should_not_expose_internal_content_when_caller_modifies_returned_bytes() {
        // given
        var image = Image.create(TestImages.PNG, Image.MAX_ICON_BYTES);

        // when
        image.content()[0] = 0;

        // then
        assertThat(image.content()).isEqualTo(TestImages.PNG);
    }
}
