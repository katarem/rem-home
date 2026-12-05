package io.github.katarem.remhome.support;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.json.JsonMapper;

/**
 * OpenID Connect provider simulated with WireMock: discovery documents, JWKS, token and UserInfo endpoints, and ID
 * tokens signed with a key generated for the test run. One instance is shared by every test context of the JVM.
 */
public final class OidcProviderMock {

    public static final String CLIENT_ID = "rem-home";
    public static final String CLIENT_SECRET = "test-client-secret";
    public static final String ISSUER_PATH = "/idp";
    public static final String WITHOUT_END_SESSION_PATH = "/idp-no-logout";
    public static final String ISSUER_PATH_PROPERTY = "test.oidc.issuer-path";

    private static final String KEY_ID = "test-signing-key";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static OidcProviderMock instance;

    private final WireMockServer server;
    private final RSAKey signingKey;

    private OidcProviderMock() {
        try {
            signingKey = new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        } catch (JOSEException keyGenerationFailure) {
            throw new IllegalStateException("Cannot generate the test signing key", keyGenerationFailure);
        }
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        stubProvider(ISSUER_PATH, true);
        stubProvider(WITHOUT_END_SESSION_PATH, false);
    }

    public static synchronized OidcProviderMock instance() {
        if (instance == null) {
            instance = new OidcProviderMock();
        }
        return instance;
    }

    public WireMockServer server() {
        return server;
    }

    public String issuer(String issuerPath) {
        return server.baseUrl() + issuerPath;
    }

    /**
     * Makes the token endpoint return an ID token for {@code claims} (which must contain {@code sub}) bound to
     * {@code nonce}, and the UserInfo endpoint return {@code claims} as well.
     */
    public void stubSuccessfulLogin(String issuerPath, String nonce, Map<String, Object> claims) {
        var tokenResponse = Map.of(
                "access_token", "test-access-token",
                "token_type", "Bearer",
                "expires_in", 300,
                "scope", "openid profile email groups",
                "id_token", idToken(issuerPath, nonce, (String) claims.get("sub")));
        server.stubFor(post(urlPathEqualTo(issuerPath + "/token")).willReturn(okJson(toJson(tokenResponse))));
        server.stubFor(get(urlPathEqualTo(issuerPath + "/userinfo")).willReturn(okJson(toJson(claims))));
    }

    /** Body of the last request received by the token endpoint of {@code issuerPath}. */
    public String lastTokenRequestBody(String issuerPath) {
        var requests = server.findAll(postRequestedFor(urlPathEqualTo(issuerPath + "/token")));
        return requests.getLast().getBodyAsString();
    }

    private String idToken(String issuerPath, String nonce, String subject) {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder()
                .issuer(issuer(issuerPath))
                .subject(subject)
                .audience(CLIENT_ID)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(5, ChronoUnit.MINUTES)))
                .claim("nonce", nonce)
                .build();
        var jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(), claims);
        try {
            jwt.sign(new RSASSASigner(signingKey));
        } catch (JOSEException signingFailure) {
            throw new IllegalStateException("Cannot sign the test ID token", signingFailure);
        }
        return jwt.serialize();
    }

    private void stubProvider(String issuerPath, boolean withEndSession) {
        var issuer = issuer(issuerPath);
        var discovery = new LinkedHashMap<String, Object>();
        discovery.put("issuer", issuer);
        discovery.put("authorization_endpoint", issuer + "/authorize");
        discovery.put("token_endpoint", issuer + "/token");
        discovery.put("userinfo_endpoint", issuer + "/userinfo");
        discovery.put("jwks_uri", issuer + "/jwks");
        if (withEndSession) {
            discovery.put("end_session_endpoint", issuer + "/logout");
        }
        discovery.put("response_types_supported", List.of("code"));
        discovery.put("subject_types_supported", List.of("public"));
        discovery.put("id_token_signing_alg_values_supported", List.of("RS256"));
        discovery.put("scopes_supported", List.of("openid", "profile", "email", "groups"));
        discovery.put("token_endpoint_auth_methods_supported", List.of("client_secret_basic"));
        discovery.put("code_challenge_methods_supported", List.of("S256"));
        server.stubFor(get(urlPathEqualTo(issuerPath + "/.well-known/openid-configuration"))
                .willReturn(okJson(toJson(discovery))));
        server.stubFor(get(urlPathEqualTo(issuerPath + "/jwks"))
                .willReturn(okJson(new JWKSet(signingKey.toPublicJWK()).toString())));
    }

    private static String toJson(Object value) {
        return JSON.writeValueAsString(value);
    }

    /** Points {@code rem-home.auth.oidc.issuer-uri} to the mock before the application discovers the provider. */
    public static final class Initializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            var issuerPath = context.getEnvironment().getProperty(ISSUER_PATH_PROPERTY, ISSUER_PATH);
            TestPropertyValues.of("rem-home.auth.oidc.issuer-uri=" + instance().issuer(issuerPath))
                    .applyTo(context);
        }
    }
}
