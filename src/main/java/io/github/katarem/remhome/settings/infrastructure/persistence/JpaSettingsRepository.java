package io.github.katarem.remhome.settings.infrastructure.persistence;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.settings.domain.Settings;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import org.springframework.stereotype.Repository;

@Repository
class JpaSettingsRepository implements SettingsRepository {

    private final SpringDataSettingsRepository settings;

    JpaSettingsRepository(SpringDataSettingsRepository settings) {
        this.settings = settings;
    }

    @Override
    public Settings get() {
        return toDomain(entity());
    }

    @Override
    public Settings getForUpdate() {
        settings.lockById(SettingsEntity.SINGLETON_ID).orElseThrow(JpaSettingsRepository::missingRow);
        return get();
    }

    @Override
    public Settings save(Settings newSettings) {
        var entity = entity();
        entity.welcomeMessage = newSettings.welcomeMessage();
        entity.wallpaperImageId =
                newSettings.wallpaper() == null ? null : newSettings.wallpaper().value();
        return toDomain(settings.saveAndFlush(entity));
    }

    private SettingsEntity entity() {
        return settings.findById(SettingsEntity.SINGLETON_ID).orElseThrow(JpaSettingsRepository::missingRow);
    }

    private static IllegalStateException missingRow() {
        return new IllegalStateException("The settings row is missing: check the migrations");
    }

    private static Settings toDomain(SettingsEntity entity) {
        return new Settings(
                entity.welcomeMessage, entity.wallpaperImageId == null ? null : new ImageId(entity.wallpaperImageId));
    }
}
