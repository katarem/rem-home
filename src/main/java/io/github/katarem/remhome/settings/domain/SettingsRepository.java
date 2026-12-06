package io.github.katarem.remhome.settings.domain;

public interface SettingsRepository {

    /** The settings of this instance; they always exist (created by the database migration). */
    Settings get();

    /**
     * Like {@link #get()}, but the settings stay locked until the transaction ends: concurrent changes are applied one
     * after the other, so none is lost and a replaced wallpaper is never left behind or referenced after deletion.
     */
    Settings getForUpdate();

    Settings save(Settings settings);
}
