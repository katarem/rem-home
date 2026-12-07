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
        assertThat(new Settings(null, null, null).welcomeMessage()).isEmpty();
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

    @Test
    void should_have_no_wallpaper_nor_favicon_when_defaults() {
        // when
        var settings = Settings.defaults();

        // then
        assertThat(settings.wallpaperId()).isEmpty();
        assertThat(settings.faviconId()).isEmpty();
    }

    @Test
    void should_keep_welcome_message_and_wallpaper_when_favicon_changes() {
        // given
        var wallpaper = ImageId.generate();
        var favicon = ImageId.generate();
        var settings = Settings.defaults().withWelcomeMessage("Hello").withWallpaper(wallpaper);

        // when
        var withFavicon = settings.withFavicon(favicon);
        var withoutFavicon = withFavicon.withoutFavicon();

        // then
        assertThat(withFavicon.faviconId()).contains(favicon);
        assertThat(withFavicon.wallpaperId()).contains(wallpaper);
        assertThat(withFavicon.welcomeMessage()).isEqualTo("Hello");
        assertThat(withoutFavicon.faviconId()).isEmpty();
        assertThat(withoutFavicon.wallpaperId()).contains(wallpaper);
        assertThat(withoutFavicon.welcomeMessage()).isEqualTo("Hello");
    }

    @Test
    void should_keep_favicon_when_wallpaper_or_welcome_message_changes() {
        // given
        var favicon = ImageId.generate();
        var settings = Settings.defaults().withFavicon(favicon);

        // when
        var changed =
                settings.withWallpaper(ImageId.generate()).withoutWallpaper().withWelcomeMessage("Hi");

        // then
        assertThat(changed.faviconId()).contains(favicon);
    }
}
