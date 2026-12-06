package io.github.katarem.remhome.catalog.infrastructure.rest;

import io.github.katarem.remhome.catalog.application.ManageApps;
import io.github.katarem.remhome.catalog.application.UploadAppIcon;
import io.github.katarem.remhome.catalog.domain.AppId;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** App catalog administration; only members of the admin group get here (see the security configuration). */
@RestController
@RequestMapping("/api/admin/apps")
class AdminAppController {

    private final ManageApps manageApps;
    private final UploadAppIcon uploadAppIcon;

    AdminAppController(ManageApps manageApps, UploadAppIcon uploadAppIcon) {
        this.manageApps = manageApps;
        this.uploadAppIcon = uploadAppIcon;
    }

    @GetMapping
    List<AdminAppResponse> listApps() {
        return manageApps.list().stream().map(AdminAppResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<AdminAppResponse> createApp(@Valid @RequestBody AppRequest request) {
        var app = manageApps.create(request.toCommand());
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(app.id().value())
                .toUri();
        return ResponseEntity.created(location).body(AdminAppResponse.of(app));
    }

    @GetMapping("/{id}")
    AdminAppResponse getApp(@PathVariable UUID id) {
        return AdminAppResponse.of(manageApps.get(new AppId(id)));
    }

    @PutMapping("/{id}")
    AdminAppResponse updateApp(@PathVariable UUID id, @Valid @RequestBody AppRequest request) {
        return AdminAppResponse.of(manageApps.update(new AppId(id), request.toCommand()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteApp(@PathVariable UUID id) {
        manageApps.delete(new AppId(id));
    }

    /** Overrides the icon with an uploaded image (PNG, JPEG, GIF, WebP, SVG or ICO, at most 1 MB). */
    @PutMapping(path = "/{id}/icon", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    AdminAppResponse uploadAppIcon(@PathVariable UUID id, @RequestPart("file") MultipartFile file) throws IOException {
        return AdminAppResponse.of(uploadAppIcon.upload(new AppId(id), file.getBytes()));
    }

    /** Obtains the icon again from its source, in the background. Not possible for uploaded icons (409). */
    @PostMapping("/{id}/icon/refresh")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void refreshAppIcon(@PathVariable UUID id) {
        manageApps.requestIconRefresh(new AppId(id));
    }
}
