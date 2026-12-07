package io.github.katarem.remhome.settings.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The single row (id 1) of instance settings, created by the database migration. */
@Entity
@Table(name = "settings")
class SettingsEntity {

    static final short SINGLETON_ID = 1;

    @Id
    private Short id;

    @Column(name = "welcome_message", nullable = false)
    String welcomeMessage;

    @Column(name = "wallpaper_image_id")
    @Nullable UUID wallpaperImageId;

    @Column(name = "favicon_image_id")
    @Nullable UUID faviconImageId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SettingsEntity() {}

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
