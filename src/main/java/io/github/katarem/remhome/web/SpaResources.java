package io.github.katarem.remhome.web;

import org.springframework.core.io.Resource;

/**
 * Location of the packaged SPA ({@code frontend/dist}, copied to {@code static/} by the build).
 *
 * @param indexHtml the entry point, with the base path placeholder still in it
 */
record SpaResources(Resource indexHtml) {

    static final String STATIC_LOCATION = "classpath:/static/";
    static final String ASSETS_LOCATION = STATIC_LOCATION + "assets/";
    static final String THEME_SCRIPT = "theme.js";
}
