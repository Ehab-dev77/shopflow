package io.shopflow.notification;

import io.shopflow.notification.domain.NotificationRepository;
import io.shopflow.notification.messaging.NotificationSender;
import io.shopflow.notification.messaging.OrderEventListener;
import io.shopflow.notification.web.NotificationController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class NotificationServiceApplicationIT {

    @Autowired
    private OrderEventListener listener;

    @Autowired
    private NotificationSender sender;

    @Autowired
    private NotificationController controller;

    @Autowired
    private NotificationRepository notifications;

    @Test
    @DisplayName("the application context loads with the listener and a sender wired")
    void contextLoads() {
        assertThat(listener).isNotNull();
        assertThat(sender).isNotNull();
        assertThat(controller).isNotNull();
        assertThat(notifications.count()).isZero();
    }
}
