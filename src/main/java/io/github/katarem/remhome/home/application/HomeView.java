package io.github.katarem.remhome.home.application;

import io.github.katarem.remhome.catalog.domain.App;
import io.github.katarem.remhome.settings.domain.Settings;
import java.util.List;

/** What a user sees on the home page: the settings and only the apps visible to them. */
public record HomeView(Settings settings, List<App> apps) {}
