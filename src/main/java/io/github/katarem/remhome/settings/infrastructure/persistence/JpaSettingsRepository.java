package io.github.katarem.remhome.settings.infrastructure.persistence;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.settings.domain.Settings;
import io.github.katarem.remhome.settings.domain.SettingsRepository;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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
        entity.wallpaperImageId = uuidOf(newSettings.wallpaper());
        entity.faviconImageId = uuidOf(newSettings.favicon());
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
                entity.welcomeMessage, imageIdOf(entity.wallpaperImageId), imageIdOf(entity.faviconImageId));
    }

    private static @Nullable UUID uuidOf(@Nullable ImageId id) {
        return id == null ? null : id.value();
    }

    private static @Nullable ImageId imageIdOf(@Nullable UUID id) {
        return id == null ? null : new ImageId(id);
    }
}
