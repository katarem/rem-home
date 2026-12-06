package io.github.katarem.remhome.web;

import io.github.katarem.remhome.identity.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI description served at {@code /v3/api-docs} and versioned in {@code openapi/rem-home.json}, from which the
 * SPA generates its types.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    /** Version of the API contract (not of the application), so releases do not change the document. */
    private static final String API_VERSION = "1";

    private static final String PROBLEM_SCHEMA = "ProblemDetail";
    private static final String FIELD_ERROR_SCHEMA = "FieldError";

    static {
        // The authenticated user comes from the security context, not from the request.
        SpringDocUtils.getConfig().addAnnotationsToIgnore(AuthenticatedUser.class);
    }

    @Bean
    OpenAPI remHomeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("rem-home API")
                        .description("API of rem-home, the self-hosted homelab launcher, used by its web UI.")
                        .version(API_VERSION)
                        .license(new License().name("MIT").identifier("MIT")))
                // Relative to wherever rem-home is served (root or sub-path).
                .servers(List.of(new Server().url("/")));
    }

    /**
     * Response bodies always contain every property (Jackson writes {@code null} values), so every property of a
     * {@code *Response} schema is required; nullable ones say so in their type.
     */
    @Bean
    OpenApiCustomizer responsePropertiesAreRequired() {
        return openApi -> openApi.getComponents().getSchemas().forEach((name, schema) -> {
            if (name.endsWith("Response") && schema.getProperties() != null) {
                schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
            }
        });
    }

    /** Every error of the API (including 401 and 403 from the security layer) is an RFC 9457 problem detail. */
    @Bean
    OpenApiCustomizer errorsAreProblemDetails() {
        return openApi -> {
            openApi.getComponents().addSchemas(FIELD_ERROR_SCHEMA, fieldErrorSchema());
            openApi.getComponents().addSchemas(PROBLEM_SCHEMA, problemDetailSchema());
            var problemResponse = new ApiResponse()
                    .description("Error described as an RFC 9457 problem detail")
                    .content(new Content()
                            .addMediaType(
                                    org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                    new MediaType().schema(new Schema<>().$ref(PROBLEM_SCHEMA))));
            openApi.getPaths()
                    .values()
                    .forEach(path -> path.readOperations()
                            .forEach(operation -> operation.getResponses().addApiResponse("default", problemResponse)));
        };
    }

    private static Schema<?> fieldErrorSchema() {
        return new ObjectSchema()
                .addProperty("field", new StringSchema().description("JSON property, for example requiredGroups[1]"))
                .addProperty("message", new StringSchema())
                .required(List.of("field", "message"));
    }

    private static Schema<?> problemDetailSchema() {
        return new ObjectSchema()
                .addProperty("type", new StringSchema())
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema())
                .addProperty(
                        "errors",
                        new ArraySchema()
                                .items(new Schema<>().$ref(FIELD_ERROR_SCHEMA))
                                .description("Invalid fields, only in validation errors (400)"))
                .required(List.of("type", "title", "status"));
    }
}
