package io.shopflow.order.messaging;

import io.shopflow.common.event.OrderPlacedEvent;
import io.shopflow.order.domain.Order;
import io.shopflow.order.domain.OrderItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Announces a placed order.
     *
     * <p>A broker failure must not undo an order the customer has already paid attention to, so
     * the exception is logged rather than rethrown: the order stands, the notification is lost.
     * Making this exactly-once would need an outbox table, which the README lists as future work.
     */
    public void publishOrderPlaced(Order order) {
        OrderPlacedEvent event = new OrderPlacedEvent(
                order.getOrderNumber(),
                order.getCustomerId(),
                order.getCustomerEmail(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getItems().stream().map(this::toLine).toList(),
                order.getPlacedAt());

        try {
            rabbitTemplate.convertAndSend(OrderPlacedEvent.EXCHANGE, OrderPlacedEvent.ROUTING_KEY, event);
            log.info("Published order.placed for {}", order.getOrderNumber());
        } catch (AmqpException e) {
            log.error("Could not publish order.placed for {}; the order itself is unaffected",
                    order.getOrderNumber(), e);
        }
    }

    private OrderPlacedEvent.Line toLine(OrderItem item) {
        return new OrderPlacedEvent.Line(
                item.getSku(), item.getProductName(), item.getQuantity(), item.getUnitPrice());
    }
}
