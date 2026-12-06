package io.github.katarem.remhome.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

/**
 * Full application in OIDC mode against the {@link OidcProviderMock} identity provider, with groups read from the
 * {@code roles} claim. The provider announces an {@code end_session_endpoint} unless
 * {@code test.oidc.issuer-path} is set to {@link OidcProviderMock#WITHOUT_END_SESSION_PATH}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(
        properties = {
            "rem-home.auth.mode=oidc",
            "rem-home.auth.oidc.client-id=" + OidcProviderMock.CLIENT_ID,
            "rem-home.auth.oidc.client-secret=" + OidcProviderMock.CLIENT_SECRET,
            "rem-home.auth.oidc.groups-claim=" + OidcModeIntegrationTest.GROUPS_CLAIM,
            "rem-home.admin-group=" + OidcModeIntegrationTest.ADMIN_GROUP,
            "rem-home.logout-url=" + OidcModeIntegrationTest.LOGOUT_URL
        })
@ContextConfiguration(initializers = {OidcProviderMock.Initializer.class, IconServerMock.Initializer.class})
@AutoConfigureMockMvc
@Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
public @interface OidcModeIntegrationTest {

    String GROUPS_CLAIM = "roles";
    String ADMIN_GROUP = "homelab_admins";
    String LOGOUT_URL = "https://auth.example.com/logout";
}
