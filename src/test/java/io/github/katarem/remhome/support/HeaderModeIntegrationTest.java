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
 * Full application in forward-auth (header) mode with MockMvc. Every test class using it shares one cached context.
 * MockMvc requests come from 127.0.0.1, which is a trusted proxy by default. Icons are downloaded from the
 * {@link IconServerMock}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(
        properties = {
            "rem-home.auth.mode=header",
            "rem-home.logout-url=" + HeaderModeIntegrationTest.LOGOUT_URL,
            "rem-home.account-url=" + HeaderModeIntegrationTest.ACCOUNT_URL,
            "rem-home.admin-group=" + HeaderModeIntegrationTest.ADMIN_GROUP
        })
@ContextConfiguration(initializers = IconServerMock.Initializer.class)
@AutoConfigureMockMvc
@Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
public @interface HeaderModeIntegrationTest {

    String LOGOUT_URL = "https://auth.example.com/logout";
    String ACCOUNT_URL = "https://auth.example.com/settings";
    String ADMIN_GROUP = "homelab_admins";
}
