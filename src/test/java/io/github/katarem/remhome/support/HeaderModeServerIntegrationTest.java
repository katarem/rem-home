package io.github.katarem.remhome.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

/**
 * Full application in forward-auth (header) mode on a real embedded Tomcat at a random port, with the same settings
 * as {@link HeaderModeIntegrationTest}. For behaviour that MockMvc cannot show: the real TCP peer address, request
 * parsing and URL normalization by Tomcat, and upload limits enforced while the request body is still being received.
 * Every test class using it shares one cached context; {@link ServerHttp} sends the requests.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "rem-home.auth.mode=header",
            "rem-home.logout-url=" + HeaderModeIntegrationTest.LOGOUT_URL,
            "rem-home.account-url=" + HeaderModeIntegrationTest.ACCOUNT_URL,
            "rem-home.admin-group=" + HeaderModeIntegrationTest.ADMIN_GROUP
        })
@ContextConfiguration(initializers = IconServerMock.Initializer.class)
@Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
public @interface HeaderModeServerIntegrationTest {}
