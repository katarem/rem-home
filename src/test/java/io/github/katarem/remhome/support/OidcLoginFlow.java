package io.github.katarem.remhome.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

/** Drives a complete authorization code login against {@link OidcProviderMock} through MockMvc. */
public final class OidcLoginFlow {

    public static final String AUTHORIZATION_PATH = "/oauth2/authorization/rem-home";
    public static final String CALLBACK_PATH = "/login/oauth2/code/rem-home";

    private OidcLoginFlow() {}

    /**
     * @param session the authenticated session
     * @param authorizationParameters query parameters of the redirect to the provider's authorization endpoint
     */
    public record OidcLogin(MockHttpSession session, MultiValueMap<String, String> authorizationParameters) {}

    /** Decoded query parameters of a redirect URL. */
    public static MultiValueMap<String, String> queryParameters(String redirectUrl) {
        var decoded = new LinkedMultiValueMap<String, String>();
        UriComponentsBuilder.fromUriString(redirectUrl)
                .build()
                .getQueryParams()
                .forEach((name, values) -> values.forEach(value ->
                        decoded.add(name, value == null ? null : URLDecoder.decode(value, StandardCharsets.UTF_8))));
        return decoded;
    }

    public static OidcLogin login(MockMvcTester mockMvc, String issuerPath, Map<String, Object> userClaims) {
        var authorization = mockMvc.get().uri(AUTHORIZATION_PATH).exchange();
        assertThat(authorization).hasStatus(HttpStatus.FOUND);
        var session =
                (MockHttpSession) authorization.getMvcResult().getRequest().getSession(false);
        var parameters = queryParameters(authorization.getResponse().getRedirectedUrl());

        OidcProviderMock.instance().stubSuccessfulLogin(issuerPath, parameters.getFirst("nonce"), userClaims);
        var callback = mockMvc.get()
                .uri(CALLBACK_PATH)
                .param("code", "test-authorization-code")
                .param("state", parameters.getFirst("state"))
                .session(session)
                .exchange();
        assertThat(callback).hasStatus(HttpStatus.FOUND);
        assertThat(callback.getResponse().getRedirectedUrl()).doesNotContain("error");
        return new OidcLogin(session, parameters);
    }
}
