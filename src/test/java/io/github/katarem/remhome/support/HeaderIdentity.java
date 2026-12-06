package io.github.katarem.remhome.support;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Forward-auth identity headers, as a trusted proxy (127.0.0.1, the MockMvc peer) would send them. */
public final class HeaderIdentity {

    private HeaderIdentity() {}

    public static RequestPostProcessor user(String username, String... groups) {
        return request -> {
            request.addHeader("Remote-User", username);
            if (groups.length > 0) {
                request.addHeader("Remote-Groups", String.join(",", groups));
            }
            return request;
        };
    }

    /** A member of the admin group configured by {@link HeaderModeIntegrationTest}, and of no other group. */
    public static RequestPostProcessor admin() {
        return user("root", HeaderModeIntegrationTest.ADMIN_GROUP);
    }
}
