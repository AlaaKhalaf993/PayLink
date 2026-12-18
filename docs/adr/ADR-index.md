# PayLink ADRs: index

Architecture decision records for the PayLink bill-payment system (Java 21, Spring Boot, PostgreSQL, modular monolith). One file per decision.

Where these go: copy the files to `docs/design/adr/`. In the report they are an appendix to section 7 (Decisions): the D-01..D-20 entries stay the product rules, these records say how the architecture decisions were reached and what they cost. No ADR restates a D entry.

## The three the architecture document requires

`docs/design/architecture.md` §8 names exactly these three, and the brief asks for three at least, so these are the ones that belong in the body of the report:

| ADR | Title | The decision |
|---|---|---|
| ADR-01 | Modular monolith, not microservices | One deployable, nine module packages with owned tables; microservices rejected because the money flow would need sagas. |
| ADR-02 | Module communication and the event transport | Modules publish `PaymentEvent` from `shared`; in-process today, RabbitMQ in docker compose in Phase 2, contract unchanged. |
| ADR-03 | Persistence and migrations | One PostgreSQL schema owned by Flyway, `ddl-auto=validate`, money as `NUMERIC(19,2)`, balances from ledger deltas. |

## The six module-level ones

These are the decisions inside Notifications, Reconciliation and Payments. They go in the appendix, or under the module they belong to:

| ADR | Title | The decision |
|---|---|---|
| ADR-04 | Notification dispatch and retries | One dispatcher per channel, 3 retries (4 attempts), then `UNDELIVERED` with a reason. Notification retries only: there are no payment retries. |
| ADR-05 | Reconciliation of a settlement file | One report per file, match by `biller_reference`, four difference types, `UNKNOWN` resolved both ways. Keyed on (biller, date) today. |
| ADR-06 | Event publication and the delivery guarantee | Publish in-transaction, consume after commit in a new transaction, no outbox: at-most-once today, at-least-once on the broker. |
| ADR-07 | Idempotency | The guard sits on the payment request, not on the append-only ledger; settlement replay is guarded per file. |
| ADR-08 | Payment state machine as one enum | One `PaymentStates` enum with a body per constant, not eight classes; illegal transitions throw. |
| ADR-09 | Error handling | Failures are stored values, a biller timeout stays `UNKNOWN`, side effects never propagate into the payment path. |

## Settled by the team, no longer inferred

- Retries: notification retries only. Payment retries do not exist and are not required.
- The state machine is one enum with eight constants, not one class per state.
- Three ADRs is the minimum; the broker is in Phase 2.
- A settlement line whose reference we do not know is reported, not skipped. Decided, implemented, and enforced by a migration.

## Still open

1. **The broker is not built.** RabbitMQ in docker compose is not in the code yet. Docker compose is Person 1's area. Until it lands, the transport is in-process and the guarantee is at-most-once (ADR-02, ADR-06).
2. **Two settlement files for one biller on one day.** Decided, not implemented: the key becomes (biller, date, file reference), which needs a field on `SettlementFileReceived`, a column and a unique constraint (ADR-05).
3. **The class diagram still shows one class per state.** It needs updating to the enum, or the ADR cited where the diagram shows classes (ADR-08).
4. **No dedupe by event id on the notification path.** Harmless in-process, a double message once the broker redelivers (ADR-06).

Prompt log: the whole pack was produced with AI help, so it gets one entry at the end.