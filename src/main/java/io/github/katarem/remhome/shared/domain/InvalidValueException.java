package io.github.katarem.remhome.shared.domain;

/**
 * A value breaks a domain rule. The API reports it as a validation error of {@link #field()}, so clients can show it
 * next to the offending input.
 */
public class InvalidValueException extends RuntimeException {

    private final String field;

    public InvalidValueException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
