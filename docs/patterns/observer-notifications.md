# Observer — notifications on payment events

Where: `com.paylink.notifications` (`NotificationObserver`, `NotificationDispatcher`,
`NotificationSender`, `NotificationSenders`, `NotificationStore`).
Owner: Person 4. The payments module only publishes an event.

## The problem

Every payment changes state: held, sent, completed, failed, unknown. The customer has to be told
about some of those, over SMS and push, and the notification must never affect the payment. The
sixth hard case says it directly: if the SMS provider is down, the payment still completes, the
SMS is retried three times and then marked undelivered.

So two things have to be true at once: the payment code must not know that notifications exist,
and a notification failure must not roll back or fail a payment.

## Code before

The direct version calls the sender from the payment service:

```java
payment = store(payment.move(PaymentTrigger.BILLER_CONFIRMED));
smsSender.send("Your payment " + payment.reference() + " is complete");
pushSender.send(...);
```

Two problems. The payment now depends on two external providers, and a provider that throws
takes the payment down with it, after the money has already moved. The tests also cannot run the
payment flow without a fake SMS provider.

## What was produced, and the critique

The notifications module was written by Person 4 with AI assistance; the prompts are in
`docs/prompt-log.md` (the Person 4 entries).

The critique is about the transaction boundary, and it is the interesting part of this pattern
here. The observer listens like this:

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
public void onPaymentEvent(PaymentEvent event) { ... }
```

`AFTER_COMMIT` is the whole point: the notification is sent only once the payment row is really
committed, so a customer is never told about a payment that then rolled back. `fallbackExecution
= true` covers the case where there is no transaction at all, which is what the tests do.

The second critique is that the observer still has to be defensive even after the commit. It
catches everything and logs, because there is no transaction left to fail. The retry policy is
not in the observer but in `NotificationDispatcher`, which is the right place: three attempts,
a short backoff, then `markUndelivered` with the last error.

## Final code

The publisher side is a plain Spring event; payments only does this:

```java
events.publish(new PaymentEvent(payment.id(), payment.accountId(), payment.reference(),
        payment.amount(), payment.status().name(), payment.failureReason(), clock.instant()));
```

The retry loop:

```java
public void deliver(Notification notification) {
    String lastError = null;
    for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
        notification.recordAttempt();
        try {
            sender.send(notification);
            notification.markSent();
            return;
        } catch (RuntimeException e) {
            lastError = describe(e);
            if (attempt < MAX_RETRIES) {
                pause();
            }
        }
    }
    notification.markUndelivered(lastError);
}
```

## Why this is Observer

The subject (the payment) publishes an event and has no reference to any observer. The observer
subscribes to that event type and reacts on its own. Adding a second observer, say a webhook or
an audit listener, adds a class and changes nothing in payments.

## What it costs

The observer runs after the commit, in the same thread. A slow SMS provider therefore slows the
request that triggered it, which is acceptable here because the dispatcher bounds the attempts,
but it is the reason the architecture note moves notifications onto the event bus in the next
phase. There is also no outbox: if the process dies between the commit and the send, that
notification is lost, and only the stored `notifications` row shows it was never delivered.
