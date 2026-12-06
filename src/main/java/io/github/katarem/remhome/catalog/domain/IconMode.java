package io.github.katarem.remhome.catalog.domain;

/** Where the icon of an app comes from. */
public enum IconMode {
    /** Discovered from the app's own web page, falling back to dashboard-icons by app name. */
    AUTO,
    /** A named icon of the dashboard-icons collection. */
    DASHBOARD_ICON,
    /** Downloaded once from an external image URL. */
    URL,
    /** Uploaded by an administrator. */
    UPLOAD
}
