package io.shopflow.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import io.shopflow.gateway.config.JwtProperties;

/**
 * The only service exposed to the outside world. It resolves downstream instances through
 * Eureka, verifies the access token once at the edge, and forwards the authenticated identity
 * to downstream services as trusted headers.
 */
@EnableDiscoveryClient
@EnableConfigurationProperties(JwtProperties.class)
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
