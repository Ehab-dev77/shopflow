package io.shopflow.notification.messaging;

import io.shopflow.notification.domain.Notification;

/**
 * Delivers a notification over its channel.
 *
 * <p>Kept as an interface so a real provider (SES, Twilio, Firebase) can be dropped in without
 * touching the listener, and so tests can assert on what would have been sent.
 */
public interface NotificationSender {

    /** @return true when the notification was accepted by the channel. */
    boolean send(Notification notification);
}
