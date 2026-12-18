# ADR-06: Event publication and the delivery guarantee

- Status: Accepted, with a known gap
- Related: ADR-02 (transport), ADR-07 (idempotency)

## Context

A payment commits, and the notification and the reconciliation trigger both hang off that commit. The event must not be published before the payment is durable, and the listener must not run inside the payment's transaction, or a failing notification would roll the payment back.

## Decision

Publish inside the payment transaction and consume after it commits, with the listener opening its own transaction (`REQUIRES_NEW` in `ReconciliationService.reconcile`). No transactional outbox.

That combination gives **at-most-once** delivery today: the event exists only in the JVM's memory between the commit and the listener call, so a crash in that window loses it, and no crash produces a duplicate.

On the broker (ADR-02) the guarantee becomes **at-least-once**: the publisher confirms, the consumer acknowledges, and a redelivery is possible after a consumer failure. Duplicates then become the consumer's problem, not the transport's.

## Alternatives rejected

- **Publish before commit.** The listener would read a payment that can still roll back, and a slow listener would hold the payment's locks.
- **Publish inside the payment transaction.** A notification failure would roll back a payment that already reached the biller. The biller does not roll back.
- **Transactional outbox.** An event row written in the same transaction as the payment, and a relay that polls and publishes it. It closes the loss window in both transports. Rejected for now because it adds a table, a poller and a cleanup job for a window that only exists between commit and an in-process call.

## Consequences

- **The gap, stated plainly:** until the broker arrives, a crash between commit and listener means the customer is never notified about a payment that succeeded. The money is safe (the payment is committed), and reconciliation still catches the settlement later, so the loss is the message, not the balance.
- **Duplicates on the broker.** `ReconciliationService` is already idempotent per (biller, file date): a file that was reconciled before returns its existing report instead of running twice. The notification path has no equivalent guard by event id today, so a redelivered event would produce a second notification. That gap belongs to the notification listener, and it is not covered by ADR-07, whose idempotency is on the payment request.
- The outbox stays the named fix if the team ever needs both guarantees at once. It is the alternative to reach for, not a new decision to invent later.

## Inferred

The at-least-once wording for the broker is how RabbitMQ behaves with publisher confirms and consumer acknowledgements; it is not written down anywhere in the team's docs. The at-most-once wording for the in-process transport follows from the code.