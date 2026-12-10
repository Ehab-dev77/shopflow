package io.shopflow.notification.web;

import io.shopflow.common.web.GatewayHeaderAuthenticationFilter.AuthenticatedUser;
import io.shopflow.notification.domain.Notification;
import io.shopflow.notification.domain.NotificationRepository;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Lets a customer read the notifications that were generated for their own account. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository notifications;

    public NotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public Page<NotificationView> myNotifications(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) {

        return notifications
                .findByCustomerIdOrderByCreatedAtDesc(user.id(), PageRequest.of(page, Math.min(size, 50)))
                .map(NotificationView::from);
    }

    public record NotificationView(
            Long id,
            String channel,
            String subject,
            String body,
            boolean sent,
            Instant createdAt
    ) {

        static NotificationView from(Notification notification) {
            return new NotificationView(
                    notification.getId(),
                    notification.getChannel().name(),
                    notification.getSubject(),
                    notification.getBody(),
                    notification.isSent(),
                    notification.getCreatedAt());
        }
    }
}
