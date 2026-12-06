package io.github.katarem.remhome.catalog.domain;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Where the icon image of an app is obtained from; uploaded icons have no source. */
public sealed interface IconSource {

    /**
     * The icons declared by the web page of the app; when none can be obtained, the dashboard-icons named after the
     * app.
     *
     * @param fallbackIconName dashboard-icons name derived from the app name, {@code null} when the name has no
     *     usable characters
     */
    record AppPage(AppUrl appUrl, @Nullable String fallbackIconName) implements IconSource {

        public AppPage {
            Objects.requireNonNull(appUrl, "app url must not be null");
        }
    }

    /** A named icon of the dashboard-icons collection. */
    record DashboardIcon(String name) implements IconSource {

        public DashboardIcon {
            Objects.requireNonNull(name, "dashboard icon name must not be null");
            if (!AppIcon.DASHBOARD_ICON_NAME.matcher(name).matches()) {
                throw new IllegalArgumentException("invalid dashboard icon name: " + name);
            }
        }
    }

    /** An external image URL. */
    record ImageUrl(String url) implements IconSource {

        public ImageUrl {
            if (!AppUrl.isValid(url)) {
                throw new IllegalArgumentException("the icon URL must be an absolute http(s) URL");
            }
        }
    }
}
