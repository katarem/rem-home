package io.github.katarem.remhome.catalog.infrastructure.rest;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** {@code iconRef} must match {@code iconMode}; violations are reported on the {@code iconRef} field. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Constraint(validatedBy = IconRefValidator.class)
@interface ValidIconRef {

    String message() default "does not match the icon mode";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
