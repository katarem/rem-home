package io.github.katarem.remhome.support;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Web server simulated with WireMock for icon discovery: it plays the homelab apps and the dashboard-icons CDN (under
 * {@link #DASHBOARD_ICONS_PATH}). One instance is shared by every test context of the JVM, so no test ever downloads
 * icons from the Internet: apps created by other tests fall back to this server and get a 404.
 */
public final class IconServerMock {

    public static final String DASHBOARD_ICONS_PATH = "/dashboard-icons";

    private static IconServerMock instance;

    private final WireMockServer server;

    private IconServerMock() {
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
    }

    public static synchronized IconServerMock instance() {
        if (instance == null) {
            instance = new IconServerMock();
        }
        return instance;
    }

    public WireMockServer server() {
        return server;
    }

    /** {@code http://localhost:<port>} followed by {@code path}. */
    public String url(String path) {
        return server.baseUrl() + path;
    }

    /** The same server under another host name, to simulate a redirect to another site. */
    public String urlOnOtherHost(String path) {
        return "http://127.0.0.1:" + server.port() + path;
    }

    /** Path of an icon of the dashboard-icons collection, as rem-home requests it. */
    public static String dashboardIconPath(String name) {
        return DASHBOARD_ICONS_PATH + "/png/" + name + ".png";
    }

    /** Points {@code rem-home.icons.dashboard-icons-base-url} to the mock. */
    public static final class Initializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            TestPropertyValues.of("rem-home.icons.dashboard-icons-base-url="
                            + instance().url(DASHBOARD_ICONS_PATH))
                    .applyTo(context);
        }
    }
}
