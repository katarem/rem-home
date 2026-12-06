package io.github.katarem.remhome.catalog.infrastructure.icon;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Icon downloads, under the {@code rem-home.icons} prefix ({@code application.yml} maps the {@code REM_HOME_ICONS_*}
 * environment variables). Invalid values fail the startup with a message that names the property.
 *
 * @param dashboardIconsBaseUrl base URL of the dashboard-icons collection, without trailing slash
 * @param timeout connect and read timeout of every request
 * @param maxBytes largest page, manifest or image read
 */
@ConfigurationProperties("rem-home.icons")
@Validated
public record IconsProperties(
        @NotNull(
                message = "rem-home.icons.dashboard-icons-base-url (REM_HOME_ICONS_DASHBOARD_ICONS_BASE_URL) "
                        + "is required")
        @Pattern(
                regexp = "^https?://\\S+$",
                message = "rem-home.icons.dashboard-icons-base-url (REM_HOME_ICONS_DASHBOARD_ICONS_BASE_URL) "
                        + "must be an absolute http(s) URL")
        String dashboardIconsBaseUrl,

        @NotNull(message = "rem-home.icons.timeout (REM_HOME_ICONS_TIMEOUT) is required")
        Duration timeout,

        @NotNull(message = "rem-home.icons.max-bytes is required") DataSize maxBytes) {

    public IconsProperties {
        if (dashboardIconsBaseUrl != null) {
            dashboardIconsBaseUrl = dashboardIconsBaseUrl.strip();
            if (dashboardIconsBaseUrl.endsWith("/")) {
                dashboardIconsBaseUrl = dashboardIconsBaseUrl.substring(0, dashboardIconsBaseUrl.length() - 1);
            }
        }
    }
}
