package io.github.katarem.remhome.settings.domain;

public interface SettingsRepository {

    /** The settings of this instance; they always exist (created by the database migration). */
    Settings get();

    Settings save(Settings settings);
}
