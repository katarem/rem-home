package io.github.katarem.remhome.catalog.application;

import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.media.domain.Image;
import java.util.Optional;

/**
 * Downloads icon images over the network. Every method returns a validated image (supported format detected from its
 * bytes, within the size limit) or empty when none could be obtained; failures are never thrown.
 */
public interface IconFetcher {

    /** The best icon declared by the web page of an app (SVG, then the largest), or its {@code /favicon.ico}. */
    Optional<Image> fromAppPage(AppUrl appUrl);

    /** A named icon of the dashboard-icons collection. */
    Optional<Image> dashboardIcon(String name);

    /** The image at an external URL. */
    Optional<Image> fromUrl(String imageUrl);
}
