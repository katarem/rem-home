package io.github.katarem.remhome.settings.infrastructure.rest;

import io.github.katarem.remhome.settings.application.ManageSettings;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/settings")
class AdminSettingsController {

    private final ManageSettings manageSettings;

    AdminSettingsController(ManageSettings manageSettings) {
        this.manageSettings = manageSettings;
    }

    @GetMapping
    SettingsResponse getSettings() {
        return SettingsResponse.of(manageSettings.get());
    }

    @PutMapping
    SettingsResponse updateSettings(@Valid @RequestBody SettingsRequest request) {
        return SettingsResponse.of(manageSettings.updateWelcomeMessage(request.welcomeMessage()));
    }

    /** Sets the wallpaper (PNG, JPEG, GIF, WebP, SVG or ICO, at most 10 MB); the previous one is deleted. */
    @PutMapping(path = "/wallpaper", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    SettingsResponse uploadWallpaper(@RequestPart("file") MultipartFile file) throws IOException {
        return SettingsResponse.of(manageSettings.setWallpaper(file.getBytes()));
    }

    @DeleteMapping("/wallpaper")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteWallpaper() {
        manageSettings.removeWallpaper();
    }

    /**
     * Sets the favicon shown in the browser tab (PNG, JPEG, GIF, WebP, SVG or ICO, at most 1 MB); the previous one is
     * deleted.
     */
    @PutMapping(path = "/favicon", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    SettingsResponse uploadFavicon(@RequestPart("file") MultipartFile file) throws IOException {
        return SettingsResponse.of(manageSettings.setFavicon(file.getBytes()));
    }

    @DeleteMapping("/favicon")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteFavicon() {
        manageSettings.removeFavicon();
    }
}
