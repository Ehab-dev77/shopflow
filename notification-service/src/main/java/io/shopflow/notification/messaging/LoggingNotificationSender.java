package io.shopflow.notification.messaging;

import io.shopflow.notification.domain.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Default sender: writes the message to the log instead of contacting a provider. This keeps the
 * project runnable with no third-party credentials. A real sender replaces this bean by being
 * declared @Primary, or by this one being removed.
 */
@Component
public class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public boolean send(Notification notification) {
        log.info("[{}] to {} | {}", notification.getChannel(), notification.getRecipient(),
                notification.getSubject());
        return true;
    }
}
