package io.shopflow.order;

import io.shopflow.order.client.ProductStockClient;
import io.shopflow.order.messaging.OrderEventPublisher;
import io.shopflow.order.service.OrderService;
import io.shopflow.order.web.OrderController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the whole application context. Unit tests pass happily while the real wiring is broken
 * — a missing bean, a bad property, a Feign client that cannot be created — and that failure
 * would otherwise only show up on deployment.
 */
@SpringBootTest
@ActiveProfiles("test")
class OrderServiceApplicationIT {

    /** RabbitMQ is not running in tests, so the publisher is replaced rather than connected. */
    @MockBean
    private OrderEventPublisher eventPublisher;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderController orderController;

    @Autowired
    private ProductStockClient productStockClient;

    @Test
    @DisplayName("the application context loads with every bean wired")
    void contextLoads() {
        assertThat(orderService).isNotNull();
        assertThat(orderController).isNotNull();
        assertThat(productStockClient)
                .as("the Feign client must be creatable from the annotation alone")
                .isNotNull();
    }
}
