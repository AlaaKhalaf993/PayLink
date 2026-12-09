package com.paylink.notifications;

public class Notification {
     private final NotificationChannel channel;
    private final String recipient;
    private final String message;
    private NotificationStatus status = NotificationStatus.PENDING;
    private int attempts = 0;

    public Notification(NotificationChannel channel, String recipient, String message) {
        this.channel = channel;
        this.recipient = recipient;
        this.message = message;
    }

    public NotificationStatus status() {
        return status;
    }

    public int attempts() {
        return attempts;
    }
}
