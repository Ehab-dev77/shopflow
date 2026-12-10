package io.shopflow.auth.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI authServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ShopFlow Auth Service")
                .version("1.0.0")
                .description("Registration, login and access token issuance for the ShopFlow platform.")
                .contact(new Contact().name("ShopFlow")));
    }
}
