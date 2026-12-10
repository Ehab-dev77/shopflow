package io.shopflow.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The event that produced this notification. Unique, so a message redelivered by the broker
     * cannot create a duplicate: the consumer is idempotent by construction.
     */
    @Column(name = "event_key", nullable = false, unique = true, length = 80)
    private String eventKey;

    @Column(name = "recipient", nullable = false, length = 180)
    private String recipient;

    @Column(name = "customer_id")
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, length = 2000)
    private String body;

    @Column(nullable = false)
    private boolean sent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "sent_at")
    private Instant sentAt;

    protected Notification() {
        // Required by JPA.
    }

    private Notification(String eventKey, String recipient, Long customerId,
                         NotificationChannel channel, String subject, String body) {
        this.eventKey = eventKey;
        this.recipient = recipient;
        this.customerId = customerId;
        this.channel = channel;
        this.subject = subject;
        this.body = body;
        this.sent = false;
        this.createdAt = Instant.now();
    }

    public static Notification forOrder(String eventKey, String recipient, Long customerId,
                                        String subject, String body) {
        return new Notification(eventKey, recipient, customerId,
                NotificationChannel.EMAIL, subject, body);
    }

    public void markSent() {
        this.sent = true;
        this.sentAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getEventKey() {
        return eventKey;
    }

    public String getRecipient() {
        return recipient;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public boolean isSent() {
        return sent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
