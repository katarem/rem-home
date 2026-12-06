package io.github.katarem.remhome.support;

import java.nio.charset.StandardCharsets;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

public final class ResponseBodies {

    private ResponseBodies() {}

    /** The response body decoded as UTF-8 (the API always answers in UTF-8). */
    public static String bodyOf(MvcTestResult response) {
        return new String(response.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
