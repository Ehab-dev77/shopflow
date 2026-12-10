package io.shopflow.notification.messaging;

import io.shopflow.common.event.OrderPlacedEvent;
import io.shopflow.notification.domain.Notification;
import io.shopflow.notification.domain.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.stream.Collectors;

@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final NotificationRepository notifications;
    private final NotificationSender sender;

    public OrderEventListener(NotificationRepository notifications, NotificationSender sender) {
        this.notifications = notifications;
        this.sender = sender;
    }

    /**
     * Records and sends the order confirmation.
     *
     * <p>RabbitMQ guarantees at-least-once delivery, so this handler must tolerate the same
     * event arriving twice: the event key is unique in the database and a repeat is skipped.
     * A malformed event is rejected so it goes to the dead-letter queue rather than being
     * redelivered in a loop.
     */
    @RabbitListener(queues = OrderPlacedEvent.QUEUE)
    @Transactional
    public void onOrderPlaced(OrderPlacedEvent event) {
        if (event == null || event.orderNumber() == null) {
            // Unrecoverable: rejecting without requeue routes the message to the DLQ,
            // instead of it being redelivered forever.
            throw new AmqpRejectAndDontRequeueException("Malformed order.placed event");
        }

        String eventKey = "order.placed:" + event.orderNumber();

        if (notifications.existsByEventKey(eventKey)) {
            log.debug("Skipping duplicate delivery of {}", eventKey);
            return;
        }

        Notification notification = Notification.forOrder(
                eventKey,
                event.customerEmail(),
                event.customerId(),
                "Your ShopFlow order %s is confirmed".formatted(event.orderNumber()),
                buildBody(event));

        if (sender.send(notification)) {
            notification.markSent();
        }

        notifications.save(notification);
        log.info("Recorded notification for order {}", event.orderNumber());
    }

    private String buildBody(OrderPlacedEvent event) {
        String lines = event.lines() == null ? "" : event.lines().stream()
                .map(line -> "  - %d x %s @ %s".formatted(
                        line.quantity(),
                        line.productName() == null ? line.sku() : line.productName(),
                        line.unitPrice()))
                .collect(Collectors.joining("\n"));

        BigDecimal total = event.totalAmount() == null ? BigDecimal.ZERO : event.totalAmount();

        return """
                Thank you for your order.

                Order number: %s
                Items:
                %s

                Total: %s %s

                We will let you know as soon as it ships.
                """.formatted(event.orderNumber(), lines, total, event.currency());
    }
}
