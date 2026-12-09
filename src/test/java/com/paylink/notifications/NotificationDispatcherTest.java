package com.paylink.notifications;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

public class NotificationDispatcherTest {
     @Test
    void marksNotificationUndeliveredAfterThreeRetriesWhenProviderIsDown() {
        NotificationSender downSender = notification -> {
            throw new NotificationSendException("SMS provider is down");
        };
        NotificationDispatcher dispatcher = new NotificationDispatcher(downSender);
        Notification notification = new Notification(
                NotificationChannel.SMS, "+20 100 000 0000", "Payment completed");

        dispatcher.deliver(notification);

        assertThat(notification.status()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(notification.attempts()).isEqualTo(4);
    }

     @Test
    void marksNotificationSentOnFirstAttemptWhenProviderWorks() {
        NotificationDispatcher dispatcher = new NotificationDispatcher(notification -> { });
        Notification notification = new Notification(
                NotificationChannel.SMS, "+20 100 000 0000", "Payment completed");

        dispatcher.deliver(notification);

        assertThat(notification.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(notification.attempts()).isEqualTo(1);
    }
}
