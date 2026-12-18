package de.patrick.schmidt.blogcms.config;

import de.patrick.schmidt.blogcms.common.ErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * OpenAPI-Dokumentation (ADR-001 Qualitätsziele, ADR-004).
 * <p>
 * Querschnittliches (Security, Fehlerantworten nach ADR-015, Locale-Parameter nach ADR-018)
 * wird zentral ergänzt; Controller tragen nur Tag und Summary.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER = "bearerAuth";
    private static final String ERROR_SCHEMA = "ErrorResponse";

    @Bean
    public OpenAPI blogCmsOpenApi(I18nProperties i18n) {
        return new OpenAPI()
                .info(new Info()
                        .title("Blog-CMS API")
                        .version("v1")
                        .description("""
                                Headless blog CMS.

                                * **Public API** (`/api/public/v1`) – no authentication, published content only.
                                * **Admin API** (`/api/admin/v1`) – requires a JWT access token \
                                (`POST /api/auth/login`, then *Authorize*).
                                * Errors use a uniform format with a stable `code` (see `ErrorResponse`).
                                * Content language: `?locale=` (supported: %s, default: %s).
                                """.formatted(String.join(", ", i18n.getSupportedLocales()), i18n.getDefaultLocale()))
                        .license(new License().name("See repository LICENSE")))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Access token from POST /api/auth/login (valid ~15 min)")));
    }

    @Bean
    public OpenApiCustomizer crossCuttingDocumentation() {
        return openApi -> {
            registerErrorSchema(openApi);
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, op) -> {
                if (path.startsWith("/api/admin/")) {
                    op.addSecurityItem(new SecurityRequirement().addList(BEARER));
                    addError(op, "401", "Missing, invalid or expired access token (UNAUTHENTICATED, TOKEN_EXPIRED)");
                    addError(op, "403", "Role or ownership insufficient, or password change required (FORBIDDEN, PASSWORD_CHANGE_REQUIRED)");
                }
                if (path.startsWith("/api/public/") && method == PathItem.HttpMethod.GET) {
                    op.addParametersItem(new QueryParameter()
                            .name("locale")
                            .description("Content language (BCP 47). Falls back to Accept-Language and the default locale.")
                            .schema(new StringSchema().example("de")));
                }
                if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/refresh")) {
                    addError(op, "401", "Invalid credentials or refresh token (UNAUTHENTICATED)");
                }
                if (path.contains("{")) {
                    addError(op, "404", "Resource not found (NOT_FOUND)");
                }
                if (method == PathItem.HttpMethod.POST || method == PathItem.HttpMethod.PUT) {
                    addError(op, "400", "Validation failed or malformed request (VALIDATION_FAILED, MALFORMED_REQUEST)");
                    if (path.startsWith("/api/admin/")) {
                        addError(op, "409", "Conflict with existing data or invalid status transition (DUPLICATE_RESOURCE, STATUS_TRANSITION_INVALID)");
                    }
                }
                if (isMultipart(op)) {
                    addError(op, "413", "File too large (PAYLOAD_TOO_LARGE)");
                    addError(op, "415", "File type not allowed or not detectable (UNSUPPORTED_MEDIA_TYPE)");
                }
            }));
        };
    }

    private static void registerErrorSchema(OpenAPI openApi) {
        ResolvedSchema resolved = ModelConverters.getInstance().resolveAsResolvedSchema(
                new io.swagger.v3.core.converter.AnnotatedType(ErrorResponse.class));
        Components components = openApi.getComponents();
        components.addSchemas(ERROR_SCHEMA, resolved.schema);
        Map<String, Schema> referenced = resolved.referencedSchemas;
        referenced.forEach((name, schema) -> {
            if (!name.equals(ERROR_SCHEMA)) {
                components.addSchemas(name, schema);
            }
        });
    }

    private static boolean isMultipart(Operation op) {
        return op.getRequestBody() != null && op.getRequestBody().getContent() != null
                && op.getRequestBody().getContent().containsKey(org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE);
    }

    private static void addError(Operation op, String status, String description) {
        ApiResponses responses = op.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            op.setResponses(responses);
        }
        if (!responses.containsKey(status)) {
            responses.addApiResponse(status, new ApiResponse()
                    .description(description)
                    .content(new Content().addMediaType("application/json",
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ERROR_SCHEMA)))));
        }
    }
}
