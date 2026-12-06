package io.github.katarem.remhome.web;

import io.github.katarem.remhome.catalog.domain.AppNotFoundException;
import io.github.katarem.remhome.catalog.domain.IconRefreshNotAllowedException;
import io.github.katarem.remhome.media.domain.ImageTooLargeException;
import io.github.katarem.remhome.media.domain.InvalidImageException;
import io.github.katarem.remhome.shared.domain.InvalidValueException;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns API errors into RFC 9457 problem details. Validation problems list every offending field in {@code errors}.
 * Spring MVC's own errors (malformed JSON, missing part, upload above the multipart limit...) are handled by the
 * superclass.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** One invalid input: {@code field} is the JSON property (for example {@code requiredGroups[1]}). */
    record FieldError(String field, String message) {}

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), String.valueOf(error.getDefaultMessage())))
                .sorted(Comparator.comparing(FieldError::field).thenComparing(FieldError::message))
                .toList();
        return ResponseEntity.badRequest().body(validationProblem(errors));
    }

    @ExceptionHandler
    ProblemDetail handleInvalidValue(InvalidValueException exception) {
        return validationProblem(List.of(new FieldError(exception.field(), exception.getMessage())));
    }

    @ExceptionHandler
    ProblemDetail handleAppNotFound(AppNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handleIconRefreshNotAllowed(IconRefreshNotAllowedException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handleImageTooLarge(ImageTooLargeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, exception.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handleInvalidImage(InvalidImageException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNSUPPORTED_MEDIA_TYPE, exception.getMessage());
    }

    private static ProblemDetail validationProblem(List<FieldError> errors) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request has invalid fields.");
        problem.setProperty("errors", errors);
        return problem;
    }
}
