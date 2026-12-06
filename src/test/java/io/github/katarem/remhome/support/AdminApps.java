package io.github.katarem.remhome.support;

import static io.github.katarem.remhome.support.CsrfTokens.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Creates apps through the admin API, as the administration UI does. */
public final class AdminApps {

    private AdminApps() {}

    /** An {@code AppRequest} body with an AUTO icon and default optional fields. */
    public static String appJson(String name, String url, String... requiredGroups) {
        var groups =
                Arrays.stream(requiredGroups).map(group -> "\"" + group + "\"").collect(Collectors.joining(","));
        return """
                {"name": "%s", "url": "%s", "requiredGroups": [%s], "iconMode": "AUTO"}
                """.formatted(name, url, groups);
    }

    /** Creates the app as an administrator and returns its id. */
    public static UUID create(MockMvcTester mockMvc, String appJson) {
        var response = mockMvc.post()
                .uri("/api/admin/apps")
                .with(HeaderIdentity.admin())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(appJson)
                .exchange();
        assertThat(response).hasStatus(HttpStatus.CREATED);
        return UUID.fromString(JsonPath.read(ResponseBodies.bodyOf(response), "$.id"));
    }
}
