package com.sigea.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Req 4: publishes the SIGEA OpenAPI metadata served by springdoc at {@code /v3/api-docs}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI sigeaOpenApi() {
        return new OpenAPI().info(new Info()
                .title("SIGEA API")
                .version("v0.0.1")
                .description("SIGEA academic management platform REST API"));
    }

}
