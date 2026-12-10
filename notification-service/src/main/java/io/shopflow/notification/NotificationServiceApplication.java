package io.shopflow.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Listens for order events and records a notification per event. Delivery to a real channel
 * (email or SMS) is deliberately left as a pluggable sender, so the messaging path can be
 * demonstrated without an external provider.
 */
@EnableDiscoveryClient
@SpringBootApplication
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
