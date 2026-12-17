# ADR-06: Event publication and what our delivery guarantee actually is

Status: Accepted for Phase 2
Deciders: team (Phase 2); extends ADR-02
Inferred: the acceptance of the loss window below is not written down anywhere in the team's material. It is what the code does.

## Context
ADR-02 chose in-process events. That choice settles how a module reaches another, but not what happens when the process dies between the payment commit and the listener. architecture.md §8 says notifications and reconciliation "move from in-process events to a broker (RabbitMQ in docker compose)" and that the PaymentEvent contract stays the same, with only the transport changing. Phase 2 code has no broker.

## Decision
1. The publisher emits inside its transaction; the listener runs after commit (@TransactionalEventListener(AFTER_COMMIT), with fallbackExecution = true so a listener still runs when there is no transaction).
2. Consumers persist their own work in REQUIRES_NEW transactions, so their writes survive independently of the publisher.
3. There is no outbox table and no replay. The event exists only in memory for the length of the call.
4. The guarantee is therefore at-most-once: a payment that rolls back never produces an event, and an event lost between commit and listener is never re-delivered.
5. When the team needs more, the change is an outbox table plus a poller, or the RabbitMQ transport named in §8. Either way PaymentEvent does not change.

## Consequences
- No notification is ever sent for a payment that did not commit. That direction is guaranteed.
- A crash in the window loses the notification silently, and the customer is never told. Reconciliation still catches the money side, because the settlement file arrives later; the message side is simply lost.
- Consumers run in whatever order the JVM dispatches them. No cross-consumer ordering is promised.
- No operational surface: nothing to monitor, nothing to drain, no dead-letter queue.
- The at-most-once behaviour is a property of the code as built, not a decision anyone recorded.

## Alternatives considered
- Transactional outbox plus a poller. The standard fix, and the smallest real change. Deferred: one more table, one scheduler, and a dedupe key per consumer.
- Broker now (RabbitMQ, §8). Deferred: infra and a second failure mode for a two-consumer Phase 2, while the in-process contract is already the same shape.
- @EventListener inside the payment transaction. Rejected in ADR-02: a rolled-back payment would already have notified the customer.
- Publishing before commit. Rejected: the consumer can read a payment that is not there yet, or that never will be.

## Traceability
architecture.md §4, §8. PaymentEvent.java, NotificationObserver.java, ReconciliationListener.java, NotificationStore.java.

## Note on the inferred part
The team wrote the intent to move to a broker; nobody wrote down "we accept at-most-once until then". Confirm this sentence with the team, or reword the ADR as "current behaviour" rather than a decision.