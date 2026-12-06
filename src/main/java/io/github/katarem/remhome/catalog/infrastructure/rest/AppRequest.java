package io.github.katarem.remhome.catalog.infrastructure.rest;

import io.github.katarem.remhome.catalog.application.AppCommand;
import io.github.katarem.remhome.catalog.domain.AppDetails;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import io.github.katarem.remhome.catalog.domain.IconMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * An app as sent by the administration UI.
 *
 * @param iconRef dashboard-icons name for {@code DASHBOARD_ICON}, image URL for {@code URL}; ignored otherwise
 */
@ValidIconRef
record AppRequest(
        @NotBlank @Size(max = AppDetails.MAX_NAME_LENGTH) String name,

        @NotBlank @Size(max = AppUrl.MAX_LENGTH) @Pattern(regexp = HTTP_URL, message = "must be an absolute http(s) URL")
        @Schema(format = "uri", example = "https://jellyfin.example.com")
        String url,

        @Size(max = AppDetails.MAX_DESCRIPTION_LENGTH) @Schema(defaultValue = "") @Nullable String description,

        @Size(max = AppDetails.MAX_REQUIRED_GROUPS) @Schema(description = "Groups allowed to see the app (any of them); empty means every authenticated user")
        @Nullable List<
                        @NotNull @Pattern(
                                regexp = GROUP_NAME,
                                message = "must be a group name of 1 to 200 characters without commas or whitespace")
                        String>
                requiredGroups,

        @Schema(defaultValue = "0") @Nullable Integer sortOrder,

        @Schema(defaultValue = "false", description = "Open the app in a new browser tab instead of the current one")
        @Nullable Boolean openInNewTab,

        @NotNull IconMode iconMode,
        @Nullable String iconRef) {

    static final String HTTP_URL = "^https?://\\S+$";
    static final String GROUP_NAME = "^[^,\\s]{1,200}$";

    AppCommand toCommand() {
        return new AppCommand(
                name,
                url,
                Objects.requireNonNullElse(description, ""),
                Objects.requireNonNullElse(requiredGroups, List.of()),
                Objects.requireNonNullElse(sortOrder, 0),
                Objects.requireNonNullElse(openInNewTab, false),
                iconMode,
                iconRef);
    }
}
