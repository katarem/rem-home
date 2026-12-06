package io.github.katarem.remhome.settings.infrastructure.rest;

import io.github.katarem.remhome.settings.domain.Settings;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record SettingsRequest(
        @NotNull @Size(max = Settings.MAX_WELCOME_MESSAGE_LENGTH) @Schema(description = "Plain text; {name} is replaced by the user's name. Empty shows the default greeting.")
        String welcomeMessage) {}
