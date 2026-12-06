package io.github.katarem.remhome.settings.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;

class SettingsTest {

    @Test
    void should_accept_welcome_message_when_it_has_500_characters() {
        // when
        var settings = Settings.defaults().withWelcomeMessage("a".repeat(500));

        // then
        assertThat(settings.welcomeMessage()).hasSize(500);
    }

    @Test
    void should_reject_welcome_message_when_it_has_more_than_500_characters() {
        assertThatThrownBy(() -> Settings.defaults().withWelcomeMessage("a".repeat(501)))
                .isInstanceOfSatisfying(
                        InvalidValueException.class,
                        exception -> assertThat(exception.field()).isEqualTo("welcomeMessage"));
    }

    @Test
    void should_strip_welcome_message_and_default_null_to_empty() {
        assertThat(Settings.defaults().withWelcomeMessage("  Hi {name}!  ").welcomeMessage())
                .isEqualTo("Hi {name}!");
        assertThat(new Settings(null, null).welcomeMessage()).isEmpty();
    }

    @Test
    void should_keep_welcome_message_when_wallpaper_changes() {
        // given
        var wallpaper = ImageId.generate();
        var settings = Settings.defaults().withWelcomeMessage("Hello");

        // when
        var withWallpaper = settings.withWallpaper(wallpaper);
        var withoutWallpaper = withWallpaper.withoutWallpaper();

        // then
        assertThat(withWallpaper.wallpaperId()).contains(wallpaper);
        assertThat(withWallpaper.welcomeMessage()).isEqualTo("Hello");
        assertThat(withoutWallpaper.wallpaperId()).isEmpty();
    }
}
