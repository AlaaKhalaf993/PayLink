package com.paylink.notifications;

public class NotificationDispatcher {
    
     private final NotificationSender sender;

    public NotificationDispatcher(NotificationSender sender) {
        this.sender = sender;
    }

    public void deliver(Notification notification) {
        // not implemented yet
    }
}
