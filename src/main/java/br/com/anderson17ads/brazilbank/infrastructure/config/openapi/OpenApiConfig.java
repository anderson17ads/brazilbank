package br.com.anderson17ads.brazilbank.infrastructure.config.openapi;

import br.com.anderson17ads.brazilbank.infrastructure.exception.ErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.TreeMap;

/**
 * What is common to the whole API documentation. What is specific to an endpoint stays in its controller.
 */
@Configuration
public class OpenApiConfig {
    private static final String BAD_REQUEST = "400";
    private static final String UNAUTHORIZED = "401";
    private static final String ACCESS_TOKEN = "access_token";
    private static final String ERROR_SCHEMA = ErrorResponse.class.getSimpleName();
    private static final String ERROR_SCHEMA_REF = "#/components/schemas/" + ERROR_SCHEMA;

    static {
        // The API writes dates as "yyyy-MM-dd HH:mm:ss", not in the ISO format springdoc assumes.
        SpringDocUtils.getConfig().replaceWithSchema(
                LocalDateTime.class, new StringSchema().example("2025-09-30 01:07:05")
        );
    }

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(ACCESS_TOKEN, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("The `access_token` returned by `POST /auth/login`")))
                .addSecurityItem(new SecurityRequirement().addList(ACCESS_TOKEN))
                .info(new Info()
                        .title("Brazil Bank API")
                        .version("v1")
                        .description("""
                                Digital bank simulation: customers, accounts, deposits, withdrawals and transfers.

                                To try it: create a customer, log in and paste the `access_token` in the **Authorize** \
                                button. Then open two accounts with the customer `id`, deposit, withdraw and transfer.\
                                """));
    }

    /**
     * Every error has the same body, every endpoint can answer 400 and every protected one can answer 401,
     * so controllers only describe when their own errors happen.
     */
    @Bean
    public OpenApiCustomizer errorResponsesCustomizer() {
        return openApi -> {
            ModelConverters.getInstance().readAll(ErrorResponse.class)
                    .forEach(openApi.getComponents()::addSchemas);
            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(OpenApiConfig::documentErrors);
        };
    }

    private static void documentErrors(Operation operation) {
        ApiResponses responses = operation.getResponses();
        responses.computeIfAbsent(BAD_REQUEST,
                status -> new ApiResponse().description("A parameter, header or body field is missing or malformed"));
        if (requiresToken(operation)) {
            responses.computeIfAbsent(UNAUTHORIZED,
                    status -> new ApiResponse().description("Missing, invalid or expired access token"));
        }
        responses.forEach((status, response) -> {
            if (isError(status)) {
                response.setContent(errorContent());
            }
        });
        operation.setResponses(sortedByStatus(responses));
    }

    /**
     * Public endpoints have an empty {@code @SecurityRequirements}; the others inherit the general rule.
     */
    private static boolean requiresToken(Operation operation) {
        return operation.getSecurity() == null || !operation.getSecurity().isEmpty();
    }

    private static ApiResponses sortedByStatus(ApiResponses responses) {
        ApiResponses sorted = new ApiResponses();
        sorted.putAll(new TreeMap<>(responses));
        return sorted;
    }

    private static boolean isError(String status) {
        return status.startsWith("4") || status.startsWith("5");
    }

    private static Content errorContent() {
        return new Content().addMediaType(
                org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                new MediaType().schema(new Schema<ErrorResponse>().$ref(ERROR_SCHEMA_REF))
        );
    }
}
