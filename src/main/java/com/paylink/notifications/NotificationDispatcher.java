package com.paylink.notifications;

public class NotificationDispatcher {
    private static final int MAX_RETRIES = 3;
    private static final int MAX_ATTEMPTS = 1 + MAX_RETRIES;

    private final NotificationSender sender;

    public NotificationDispatcher(NotificationSender sender) {
        this.sender = sender;
    }

    public void deliver(Notification notification) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            notification.recordAttempt();
            try {
                sender.send(notification);
                notification.markSent();
                return;
            } catch (NotificationSendException e) {
                // the provider failed: try again until the attempts run out
            }
        }
        notification.markUndelivered();
    }
}
