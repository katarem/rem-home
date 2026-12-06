package io.github.katarem.remhome.web;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.core.util.Separators.Spacing;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps {@code openapi/rem-home.json}, the contract the SPA generates its types from, in sync with the API. When the API
 * changes on purpose, regenerate the contract with {@code ./gradlew test -PupdateOpenApi} and review the diff.
 */
@HeaderModeIntegrationTest
class OpenApiContractIT {

    private static final Path DEFAULT_CONTRACT = Path.of("openapi", "rem-home.json");

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void should_match_versioned_contract_when_api_description_is_generated() throws IOException {
        // given
        var contract = contractPath();

        // when
        var response =
                mockMvc.get().uri("/v3/api-docs").header("Remote-User", "alice").exchange();

        // then
        assertThat(response).hasStatusOk();
        var generated = normalize(response.getResponse().getContentAsString(StandardCharsets.UTF_8));
        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(contract, generated, StandardCharsets.UTF_8);
        }
        assertThat(Files.readString(contract, StandardCharsets.UTF_8))
                .as("%s is outdated: run ./gradlew test -PupdateOpenApi and review the diff", contract)
                .isEqualTo(generated);
    }

    private static Path contractPath() {
        var configured = System.getProperty("openapi.contract");
        return configured == null || configured.isBlank() ? DEFAULT_CONTRACT : Path.of(configured);
    }

    /** Sorted keys and stable two-space indentation, so the versioned file only changes when the API does. */
    private String normalize(String json) {
        var tree = sortKeys(jsonMapper.readValue(json, Object.class));
        var printer = new DefaultPrettyPrinter()
                .withSeparators(Separators.createDefaultInstance().withObjectNameValueSpacing(Spacing.AFTER));
        return jsonMapper.writer().with(printer).writeValueAsString(tree) + "\n";
    }

    private static Object sortKeys(Object value) {
        if (value instanceof Map<?, ?> map) {
            var sorted = new TreeMap<String, Object>();
            map.forEach((key, child) -> sorted.put(String.valueOf(key), sortKeys(child)));
            return sorted;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(OpenApiContractIT::sortKeys).toList();
        }
        return value;
    }
}
