package com.example.financial_api.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

// Configures the Swagger UI (http://localhost:8080/swagger-ui.html): title and the
// "Authorize" button where you paste the token you got from /auth/login.
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Financial API",
        version = "1.0.0",
        description = "Simulated financial wallet: accounts, deposits, withdrawals and investments. "
                + "No real money is involved."))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
