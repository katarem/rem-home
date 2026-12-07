package io.github.katarem.remhome.web;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the SPA: content-hashed build assets are cached for a year; {@code index.html} and {@code theme.js}, whose
 * names never change, are revalidated on every load.
 */
@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {

    /** Vite puts a content hash in every file name under {@code assets/}, so a changed file gets a new URL. */
    private static final CacheControl IMMUTABLE_ASSETS =
            CacheControl.maxAge(Duration.ofDays(365)).immutable();

    @Bean
    SpaResources spaResources(ResourceLoader resourceLoader) {
        return new SpaResources(resourceLoader.getResource(SpaResources.STATIC_LOCATION + "index.html"));
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(SpaResources.ASSETS_LOCATION)
                .setCacheControl(IMMUTABLE_ASSETS);
        // Blocking script that applies the light/dark class before the first paint (see frontend/index.html).
        registry.addResourceHandler("/" + SpaResources.THEME_SCRIPT)
                .addResourceLocations(SpaResources.STATIC_LOCATION)
                .setCacheControl(CacheControl.noCache());
    }
}
