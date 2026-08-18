package zw.co.clins.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Serves interactive API documentation at {@code /swagger-ui.html}. Every
 * operation is declared to need the bearer token, so the "Authorize" button in
 * the UI applies a JWT to all requests.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI carMaintenanceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Car Maintenance System API")
                        .version("v1")
                        .description("""
                                Multi-role workshop management: work orders, inventory and purchasing,
                                billing and payments, assets, telemetry and reporting.

                                Obtain a token from POST /api/auth/login, then click Authorize and paste it.
                                """)
                        .contact(new Contact().name("Clins")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme()
                                .name(BEARER)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
