package io.shopflow.notification.messaging;

import io.shopflow.common.event.OrderPlacedEvent;
import io.shopflow.notification.domain.Notification;
import io.shopflow.notification.domain.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderEventListenerTest {

    @Mock
    private NotificationRepository notifications;

    private RecordingSender sender;
    private OrderEventListener listener;

    @BeforeEach
    void setUp() {
        sender = new RecordingSender(true);
        listener = new OrderEventListener(notifications, sender);
    }

    @Test
    @DisplayName("an order event produces one notification addressed to the customer")
    void createsNotification() {
        when(notifications.existsByEventKey("order.placed:SF-20261210-ABC123")).thenReturn(false);

        listener.onOrderPlaced(event());

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(captor.capture());
        Notification saved = captor.getValue();

        assertThat(saved.getRecipient()).isEqualTo("ahmed@example.com");
        assertThat(saved.getCustomerId()).isEqualTo(1L);
        assertThat(saved.getSubject()).contains("SF-20261210-ABC123");
        assertThat(saved.getBody()).contains("2 x Laptop").contains("50000.00").contains("EGP");
        assertThat(saved.isSent()).isTrue();
    }

    @Test
    @DisplayName("a redelivered event is ignored, so the customer is not notified twice")
    void isIdempotent() {
        when(notifications.existsByEventKey("order.placed:SF-20261210-ABC123")).thenReturn(true);

        listener.onOrderPlaced(event());

        verify(notifications, never()).save(any());
        assertThat(sender.sentCount).isZero();
    }

    @Test
    @DisplayName("a notification the sender rejected is still recorded, marked unsent")
    void recordsFailedDelivery() {
        listener = new OrderEventListener(notifications, new RecordingSender(false));
        when(notifications.existsByEventKey(any())).thenReturn(false);

        listener.onOrderPlaced(event());

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(captor.capture());

        assertThat(captor.getValue().isSent())
                .as("an undelivered notification must be visible, not silently dropped")
                .isFalse();
    }

    @Test
    @DisplayName("a malformed event is rejected to the dead-letter queue rather than retried forever")
    void rejectsMalformedEvent() {
        OrderPlacedEvent malformed = new OrderPlacedEvent(
                null, 1L, "ahmed@example.com", BigDecimal.TEN, "EGP", List.of(), Instant.now());

        assertThatThrownBy(() -> listener.onOrderPlaced(malformed))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verify(notifications, never()).save(any());
    }

    @Test
    @DisplayName("an event with no lines still produces a readable notification")
    void handlesEmptyLines() {
        when(notifications.existsByEventKey(any())).thenReturn(false);

        listener.onOrderPlaced(new OrderPlacedEvent("SF-20261210-EMPTY1", 1L, "ahmed@example.com",
                BigDecimal.ZERO, "EGP", List.of(), Instant.now()));

        verify(notifications).save(any(Notification.class));
    }

    private OrderPlacedEvent event() {
        return new OrderPlacedEvent(
                "SF-20261210-ABC123",
                1L,
                "ahmed@example.com",
                new BigDecimal("50000.00"),
                "EGP",
                List.of(new OrderPlacedEvent.Line("SKU-LAPTOP", "Laptop", 2, new BigDecimal("25000.00"))),
                Instant.parse("2026-12-10T10:15:30Z"));
    }

    /** Test double that records what would have been sent. */
    private static final class RecordingSender implements NotificationSender {

        private final boolean accept;
        private int sentCount;

        private RecordingSender(boolean accept) {
            this.accept = accept;
        }

        @Override
        public boolean send(Notification notification) {
            if (accept) {
                sentCount++;
            }
            return accept;
        }
    }
}
