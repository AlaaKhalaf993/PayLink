# ADR-04: Notification dispatch with per-channel senders and three retries

Status: Accepted
Deciders: team (Phase 2, Person 4 module)
Note: module-level ADR. If the report carries only three ADRs, this file becomes a section of the modules document.

## Context
FR-22 requires the customer to be told the amount, the reference, and, when a payment fails, the reason. Phase 2 has no real SMS, push or email gateway. Hard case 5 is the SMS provider being down: the payment must still complete. The old code sent from memory, retried inside the caller, and let a provider exception escape to the payment.

## Decision
1. NotificationObserver reacts to PaymentEvent after the payment commits (ADR-02), creates a Notification row with status PENDING, and records the recipient.
2. The message text comes from NotificationTemplates: amount, reference, and the failure reason for a failed payment.
3. NotificationSenders picks one sender per channel (SmsSender, PushSender, EmailSender). All three are mocks that log; the interface is the port a real provider plugs into.
4. NotificationDispatcher sends, and on failure retries up to three times with a short fixed backoff (200 ms today), then marks the row UNDELIVERED with failure_reason. retry_count is 0..3 (database CHECK), so a fully failed notification shows four attempts (the first plus three retries).
5. Writes go through NotificationStore (REQUIRES_NEW), and the observer catches RuntimeException. Nothing a provider does reaches the payment.

## Consequences
- A dead SMS provider leaves the payment COMPLETED and the notification UNDELIVERED with a reason. That is hard case 5, covered by a test.
- Every attempt is persisted, so support and the audit trail can answer "was the customer told, and how many times".
- Swapping a mock for a real gateway is one class, no change in the observer or the template.
- Retries are synchronous inside the listener, so a slow provider holds that thread. Acceptable with mocks; the fix is a scheduled retry, not a longer wait.
- Four attempts and no dead-letter queue: a notification that fails four times is finished, not queued for later.
- A crash between the PENDING write and the result write leaves a row that says nothing about what happened.

## Alternatives considered
- Send inline from the payment service. Rejected: it couples payments to notifications and puts a provider timeout on the money path.
- Queue notifications and retry from a worker. Deferred: needs a scheduler or a broker, and Phase 2 has neither (ADR-06).
- Fail the payment when the notification fails. Rejected: FR-22 and basic sense. The customer's money is not the provider's problem.
- One generic sender with a channel switch. Rejected: every new channel would edit the dispatcher, and the glossary already names NotificationObserver as the pattern interface.

## Traceability
FR-22, hard case 5, architecture.md §5. NotificationObserver.java, NotificationTemplates.java, NotificationSenders.java, NotificationDispatcher.java, NotificationStore.java, Notification.java, V3__notifications_recipient_and_reason.sql, NotificationDispatcherTest, NotificationRepositoryTest, NotificationTemplatesTest.