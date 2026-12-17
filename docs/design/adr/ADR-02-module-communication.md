# ADR-02: Modules talk through in-process domain events, not direct calls

Status: Accepted
Deciders: team (Phase 2 architecture); implemented in notifications and reconciliation

## Context
architecture.md §4 forbids one module importing another. Two Phase 2 modules have to react to things other modules do: notifications must tell the customer when a payment completes or fails (FR-22), and reconciliation must process the settlement file the billers module receives (FR-26). Both also need data owned elsewhere: the customer's mobile number (accounts) and the payment's status and amount (payments).

## Decision
1. Events live in com.paylink.shared, one record each: PaymentEvent(paymentId, accountId, reference, amount, newStatus, failureReason, occurredAt) and SettlementFileReceived(billerId, fileDate, lines).
2. The owning module publishes with ApplicationEventPublisher inside its own transaction.
3. Consumers listen with @TransactionalEventListener(phase = AFTER_COMMIT), so nothing runs for a payment that rolls back.
4. Data a consumer needs from another module arrives through a port the consumer defines (AccountContactPort, PaymentsPort). No consumer queries another module's tables.
5. Consumer writes open their own transaction (NotificationStore uses REQUIRES_NEW).

## Consequences
- payments has no reference to notifications or reconciliation. A new consumer is a new listener, not an edit to the publisher.
- A rolled-back payment produces no notification and no reconciliation entry.
- The shared package becomes a coupling point: a new field on PaymentEvent touches every consumer, so the contract is agreed with the other owners before the code.
- Two stubs sit in main until their owners ship the real ports: StubAccountContactPort (accounts) and StubPaymentsPort (payments). Known debt; the demo runs on them.
- Events are delivered in-process only. What that costs is ADR-06.
- A listener that throws cannot roll back the payment; it can only lose its own work. Hence the catch-and-log rule in ADR-09.

## Alternatives considered
- Direct calls (PaymentService calls NotificationService). Rejected: it creates the dependency §4 forbids, and a provider failure inside the payment path would fail a payment for a reason that has nothing to do with money.
- @EventListener with no transaction phase. Rejected: it runs inside the payment transaction, so a notification could go out for a payment that later rolls back, and a listener exception would roll the payment back.
- A broker now (RabbitMQ, named in §8). Deferred; see ADR-06.

## Traceability
architecture.md §4, §8. PaymentEvent.java, SettlementFileReceived.java. NotificationObserver.java, NotificationStore.java, ReconciliationListener.java, AccountContactPort.java, PaymentsPort.java.