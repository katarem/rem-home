package io.github.katarem.remhome.catalog.domain;

public class AppNotFoundException extends RuntimeException {

    public AppNotFoundException(AppId id) {
        super("App " + id + " does not exist");
    }
}
