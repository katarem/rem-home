package io.github.katarem.remhome.catalog.infrastructure.rest;

import io.github.katarem.remhome.catalog.domain.AppIcon;
import io.github.katarem.remhome.catalog.domain.AppUrl;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

class IconRefValidator implements ConstraintValidator<ValidIconRef, AppRequest> {

    @Override
    public boolean isValid(AppRequest request, ConstraintValidatorContext context) {
        if (request == null || request.iconMode() == null) {
            return true;
        }
        var ref = request.iconRef();
        var error = switch (request.iconMode()) {
            case DASHBOARD_ICON ->
                ref != null && AppIcon.DASHBOARD_ICON_NAME.matcher(ref).matches()
                        ? null
                        : "must be a dashboard-icons name (lowercase letters, digits and dashes, up to 100)";
            case URL -> AppUrl.isValid(ref) ? null : "must be an absolute http(s) image URL";
            case AUTO, UPLOAD -> null;
        };
        if (error == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(error)
                .addPropertyNode("iconRef")
                .addConstraintViolation();
        return false;
    }
}
