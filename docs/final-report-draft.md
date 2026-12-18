# PayLink — Year Work Project Final Report

## 1. Overview and Official Roles

### Project overview

PayLink is a Java 21 and Spring Boot 4.2 digital-wallet and bill-payment backend for Egypt. It supports customer and agent wallet operations, biller catalog lookup and payment, fee and fraud rules, notifications, reconciliation and refunds. PostgreSQL 17 is the primary database; Maven is the build tool; Docker Compose provides the local stack; JaCoCo and Checkstyle are integrated into `mvn verify`; GitHub Actions provides CI/CD. The documented architecture is a hexagonal modular monolith.

Core modules: `accounts`, `catalog`, `billers`, `fees`, `fraud`, `payments`, `notifications`, `reconciliation`, and shared `shared`/cross-cutting audit code.

### Ownership and role record

The repository has inconsistent role tables and person numbers. The following table separates the strongest documented records rather than silently combining them.

| Documented role               | Phase 1 evidence                                                                                                                                                                                            | Phase 2 evidence                                                                                                                                                              | Name/owner                                                                                       |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------ |
| Requirements / Product Lead   | README: requirements and fees/fraud ownership; [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): Person 1 owns wallet/product scope                | [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): final-report assembly and demo scenarios                           | Alaa (README/`docs/design/ownership.md`)                                                         |
| Quality / DevOps Lead         | README: repository, Docker, CI and billers described for Person 3; [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): Person 2 for payments/quality | [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): GitHub Actions, JaCoCo gate, deployment, rollback and load test    | Abdelrahman Ahmed Ashry / Abdelrahman (payments); Shaza (billers/quality)                        |
| Architecture Lead             | `docs/design/README.md`: Abdelrahman Ahmed Ashry owns architecture, glossary and diagrams                                                                                                                   | [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): architecture/events lead is Person 4                               | Abdelrahman Ahmed Ashry / Abdelrahman; Mariam Mohamed Ali owns Phase 2 events and reconciliation |
| Data / Integration Lead       | README: catalog, notifications, ER and reconciliation                                                                                                                                                       | [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): Person 4 owns notifications, reconciliation and RabbitMQ consumers | Mariam Mohamed Ali                                                                               |
| Billers / Infrastructure Lead | [tagged assignment](c:/Users/G15/Documents/Codex/2026-12-18/new-chat/outputs/paylink-task-assignments.md): Person 3 owns billers and infrastructure                                                         | Phase 2: Docker/Compose, ElectroCo v2 and local/cloud deployment comparison                                                                                                   | Shaza                                                                                            |

The repository does not contain one authoritative, name-based Phase 1/Phase 2 role matrix. [TODO: verify the submitted team list and replace the split roles above with the signed, official team sheet.]

## 2. Architecture and ADRs

### Architecture summary

PayLink is a single Spring Boot deployable organized into module packages. The `payments` module is the orchestrator: it calls `catalog`, `fees`, `fraud`, `accounts`, and `billers`, while provider-facing details remain behind ports/adapters. Cross-module calls use consumer-owned ports, and modules are intended to own and only read/write their own tables. The architecture document records documented SQL exceptions and identifies current boundary violations that should not be presented as fully resolved.

Key flows:

- Payment: inquiry → fraud and wallet checks → hold funds → send to biller → COMPLETED, FAILED, or UNKNOWN.
- Refund: failed-payment refunds reverse ledger entries; completed-payment refunds use a separate `RefundRequest` approval process and do not change the payment status.
- UNKNOWN: the payment keeps its hold and may be resolved by callback, re-query or settlement evidence; an ambiguous timeout is not guessed as FAILED.
- Notification/reconciliation: both are external to the payment transaction and receive payment/settlement events.

The 8-state machine has 9 allowed transitions. `COMPLETED`, `REJECTED`, and `REFUNDED` are final states in the documented design.

### ADR catalogue

| ADR    | Decision                                                                              | Rationale / trade-off                                                                                                                       |
| ------ | ------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| ADR-01 | One Spring Boot modular monolith, not microservices                                   | Simplifies build/deploy and local money transactions; avoids distributed sagas, but creates a shared runtime and a whole-app failure domain |
| ADR-02 | Module events use `PaymentEvent` in `shared`; in-process now, RabbitMQ in Phase 2     | Decouples notifications/reconciliation without changing the contract; broker operational complexity and duplicate handling remain           |
| ADR-03 | Single PostgreSQL schema, Flyway migrations and `ddl-auto=validate`                   | Reproducible schema and exact money storage; modules may technically read cross-module tables, and coordinated migrations are required      |
| ADR-04 | Notification dispatcher retries 3 times (4 attempts), then `UNDELIVERED`              | Keeps notification failure outside the payment path; no scheduled resend and no paging/alerting                                             |
| ADR-05 | Settlement reconciliation matches by biller reference and produces review differences | Safest unmatched/failed/amount handling; the (biller, date) key is not yet sufficient for multiple files per day                            |
| ADR-06 | Publish after commit; no transactional outbox                                         | In-process delivery is at-most-once; broker delivery is at-least-once, with redeliveries and no complete dedupe on notifications            |
| ADR-07 | Idempotency at the payment-request boundary                                           | Prevents duplicate charges before a hold; relies on the caller retaining a key and does not make the ledger itself deduplicating            |
| ADR-08 | State pattern implemented as one enum (`PaymentStates`)                               | One compact transition table is easy to test; it changes the class diagram and has a runtime `valueOf(status.name())` coupling              |
| ADR-09 | Store failures as values; side effects never propagate into payment money flow        | Prevents notification/provider faults from rolling back payment success; UNKNOWN and reconciliation require explicit operational ownership  |

### RabbitMQ evolution

The current Compose stack includes RabbitMQ 4 and sets `PAYLINK_BROKER_ENABLED=true`, while the default Spring configuration can remain in-process. The intended topology uses durable exchanges `paylink.payments` and `paylink.settlements`, separate consumer queues, dead-letter exchange `paylink.dlx`, publisher confirms and manual consumer acknowledgement. `PaymentEvent` uses `eventId` for dedupe and `SettlementFileReceived` uses `fileRef` for settlement-file identity.

Actual implementation status should be verified against the running stack; RabbitMQ configuration and consumer classes are present, but at least one ADR explicitly records unresolved delivery and dedupe gaps. [TODO: attach a successful RabbitMQ smoke/e2e log or mark broker validation incomplete.]

## 3. Design Patterns Catalogue

| Pattern                 | Exact implementation paths                                                                                                                                                                                                    | Problem / reason                                                                                                          | Honest trade-off                                                                                                                                |
| ----------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| State                   | `src/main/java/com/paylink/payments/PaymentStatus.java`, `PaymentTrigger.java`, `PaymentState.java`, `PaymentStates.java`, `PaymentStateMachine.java`; test `src/test/java/com/paylink/payments/PaymentStateMachineTest.java` | Enforces only the allowed life-cycle transitions and prevents invalid/refund paths                                        | Enum bodies are compact; they duplicate status/trigger names and the class diagram is stale                                                     |
| Strategy                | `src/main/java/com/paylink/fees/FeeStrategy.java`, `FixedFeeStrategy.java`, `PercentageFeeStrategy.java`, `TieredFeeStrategy.java`, `FeeCalculationAdapter.java`; tests under `src/test/java/com/paylink/fees/`               | Isolates fixed, percentage and tiered fee formulas and promotion override behavior                                        | One strategy and mapping update is needed for each new formula; an unused alternate `payments/adapter/JdbcFeePort.java` remains in the checkout |
| Chain of Responsibility | `src/main/java/com/paylink/fraud/FraudRule.java`, `BlockedAccountRule.java`, `SinglePaymentLimitRule.java`, `DailyPaymentLimitRule.java`, `VelocityRule.java`, `FraudChain.java`; tests `src/test/java/com/paylink/fraud/`    | Runs independent fraud/limit rules in order and stops on the first rejection                                              | `@Order` affects behavior; a fallback `payments/adapter/ChainFraudPort.java` duplicates only part of the policy                                 |
| Adapter + Factory       | `src/main/java/com/paylink/billers/BillerAdapter.java`, `BillerAdapters.java`, `BillerConfig.java`; `billers/aquaco/`, `billers/electroco/`, `billers/topupnet/`                                                              | Converts three different protocols into PayLink inquiry/payment operations and isolates timeout/error semantics           | Biller map is fixed at startup; unknown seeded configuration is detected on request, not startup                                                |
| Observer                | `src/main/java/com/paylink/notifications/NotificationObserver.java`, `NotificationDispatcher.java`, `NotificationSender.java`, `NotificationSenders.java`, `NotificationStore.java`                                           | Publishes payment notifications outside the payment transaction and keeps provider failures from affecting money movement | Observer/retry work runs in the request thread; no outbox means an event after commit can be lost                                               |
| Command                 | `src/main/java/com/paylink/payments/RetryCommand.java`, `UnknownPaymentRetryJob.java`, `src/main/java/com/paylink/billers/BillerAdapter.java` (`status`)                                                                      | Separates UNKNOWN re-query timing, scheduling and one-payment read-back operation                                         | RetryCommand does not distinguish failed-from-biller from cannot-be-asked, and is tied to the `Payment` persistence model                       |

## 4. Tests, Coverage and Performance

### Existing generated evidence

A fresh local `mvnw.cmd clean verify` completed successfully on 2026-12-18 at 16:26:45 (+02:00). The resulting Surefire reports contain 325 tests across 67 suites, with 0 failures, 0 errors and 0 skipped tests. JaCoCo CSV totals are 1,974 covered lines and 561 missed lines, for **77.87% line coverage** (`1974 / (1974 + 561)`). The Maven gate is configured at 70% (`jacoco.minimum` in `pom.xml`), and the build log ends with `All coverage checks have been met` and `BUILD SUCCESS`. Checkstyle reports 0 violations, but the same log contains numerous `[WARN]` messages about indentation and missing Javadoc; describe this as a passing build with warnings, not a warning-free build. Keep the full log or the matching CI artifact with the submission evidence.

The README is now stale: it still describes roughly 65% coverage and a 0.60 gate, while this run reports 77.87% and `pom.xml` sets 0.70. Update the README to the measured result so the repository has one consistent figure. The earlier Maven-cache lock issue is resolved for this successful run.

### Hard cases

| HC   | Case                               | How tested                                                                                                                                          | Status/result                                                                 |
| ---- | ---------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| HC-1 | Duplicate payment request          | `PaymentServiceTest.sameRequestTwiceMakesOnePayment`                                                                                                | PASS                                                                          |
| HC-2 | ElectroCo answers after 12 seconds | `PaymentServiceTest.timeoutLeavesTheMoneyHeld`; simulated timeout, not a real 12-second ElectroCo call                                              | PARTIAL — UNKNOWN and held money are verified; real-delay integration is TODO |
| HC-3 | AquaCo refuses                     | `AquaCoAdapterTest.errorCodeMeansRefused`                                                                                                           | PASS                                                                          |
| HC-4 | Two simultaneous wallet payments   | `WalletPortConcurrencyTest.twoSimultaneousHoldsCannotSpendTheSameBalanceTwice`                                                                      | PASS                                                                          |
| HC-5 | SMS provider unavailable           | `NotificationDispatcherTest.marksNotificationUndeliveredAfterThreeRetriesWhenProviderIsDown`                                                        | PASS                                                                          |
| HC-6 | Duplicate TopUpNet callback        | `PaymentServiceTest.duplicateCallbackIsAppliedOnce`; `TopUpNetCallbackHandlerTest.aRepeatedCallbackIsPassedOnEveryTimeAndPaymentsDecidesToIgnoreIt` | PASS                                                                          |
| HC-7 | Settlement lists a failed payment  | `ReconciliationServiceTest.aFailedPaymentListedInTheFileIsFlaggedForReview`                                                                         | PASS                                                                          |
| HC-8 | Add a new biller                   | `NewBillerTest.aNewBillerIsAddedByRegisteringOneMoreAdapter`                                                                                        | PASS                                                                          |

### Load test

`docs/performance.md` defines NFR-02 as 100 payments/second for 60 seconds, about 6,000 payments. The seed creates 200 verified accounts with 500 EGP wallets, and the Java 21 virtual-thread generator reports outcome count, throughput and p50/p95/p99 latency. It passes only if at least 95% reach COMPLETED and achieved throughput is at least 95% of target.

| Metric            | Target           | Measured                                |
| ----------------- | ---------------- | --------------------------------------- |
| Payments sent     | 6,000            | [TODO: paste workflow/generator output] |
| Reached COMPLETED | >= 5,700         | [TODO: paste workflow/generator output] |
| Throughput        | >= 95 payments/s | [TODO: paste workflow/generator output] |
| p50 latency       | Not specified    | [TODO: paste workflow/generator output] |
| p95 latency       | Not specified    | [TODO: paste workflow/generator output] |
| p99 latency       | Not specified    | [TODO: paste workflow/generator output] |

The load test is on demand through `.github/workflows/load.yml`; it is not a pull-request gate.

## 5. Change Request — ElectroCo v2

ElectroCo v2 uses a JSON v2 contract with renamed fields, amounts in piasters and HMAC-SHA256 signing. The change was isolated in the `billers/electroco` adapter package: protocol JSON mapping, signing and status handling remain inside `ElectroCoAdapter`, `ElectroCoJson`, and `ElectroCoSigner`; `PaymentService` continues to depend only on `BillerAdapter`.

Actual diff-stat for commit `957674c` (ElectroCo v2 implementation):

```text
 .../billers/electroco/ElectroCoAdapter.java        | 33 ++++++++--------
 .../paylink/billers/electroco/ElectroCoJson.java   | 44 ++++++++--------
 .../paylink/billers/electroco/ElectroCoStatus.java | 4 +-
 3 files changed, 46 insertions(+), 35 deletions(-)
```

The current worktree is clean; `git diff --stat` returned no output. The exact command to reproduce a new change-request diff is:

```bash
git diff --stat <base-branch>...<change-branch>
git diff --name-only <base-branch>...<change-branch>
```

[TODO: paste the diff-stat for the final ElectroCo v2 feature branch or tag submitted for grading.]

## 6. CI/CD Pipeline, Local Deployment and Cloud Comparison

### CI/CD

`.github/workflows/ci.yml` is triggered by pushes to every branch and pull requests to `main`.

- Java 21 Temurin setup and Maven cache.
- `./mvnw -B clean verify`: tests, JaCoCo report/check and Checkstyle.
- Coverage summary from `target/site/jacoco/jacoco.csv`.
- Test and JaCoCo artifacts uploaded even on failure.
- Docker image build depends on a successful build/test job.
- Smoke job starts the complete Compose stack, waits for health, prints logs on failure and removes volumes.
- `main` deployment is enabled only through `vars.DEPLOY_ENABLED == 'true'` and runs on a self-hosted runner after build, image and smoke jobs.

Separate `.github/workflows/e2e.yml` performs a live mock-biller payment; `.github/workflows/load.yml` is the on-demand NFR-02 runner.

### Deploy and rollback

`scripts/deploy.sh`:

1. Creates `.env` from `.env.example` if missing.
2. Saves `paylink-app:latest` as `paylink-app:previous`.
3. Runs `docker compose up -d --build`.
4. Waits for application health.
5. Captures app logs and invokes rollback if health verification fails.

`scripts/rollback.sh` requires the `paylink-app:previous` image, retags it as `latest`, restarts only the app without rebuilding, and waits for health. Rollback is image-based and cannot undo a database migration.

### Deployment comparison

`docs/deployment-comparison.md` compares local Docker Compose, a cloud VM and a managed container service using cost, scaling, setup effort, operational risk, rollback and course/production fit.

- **Local Compose:** lowest setup cost and appropriate for coursework/demos, but the laptop is a single point of failure and has no default backup or public callback address.
- **Cloud VM:** lower than managed containers and supports public callbacks, but requires OS security, patching and manual backup/rollback operations.
- **Managed container service:** best scaling, public address and platform rollback, with managed-database backups and point-in-time recovery; higher setup/cost and potential provider lock-in.

Recommended final state: Docker Compose for development/course delivery; managed containers plus a managed database for a real-money deployment. VM is an acceptable cheaper pilot if operations can maintain it.

## 7. AI Usage and Lessons Learned

The prompt log is `docs/prompt-log.md`. It contains 31 numbered entries and a large dated table. The log does not provide one canonical final summary. A direct lead-label count of dated table rows gives:

| Literal/log label                   | Count |
| ----------------------------------- | ----: |
| Accepted                            |    42 |
| Fixed                               |    53 |
| Rejected                            |     1 |
| Wrong                               |     3 |
| Applied                             |    21 |
| Deferred                            |     1 |
| Sent / Incomplete / malformed-other |     2 |

Therefore, the repository documents at least **42 accepted**, **53 fixed/corrected**, and **1 explicitly rejected** prompt verdict rows. “Applied” and “Wrong” have ambiguous categories and are not relabeled; [TODO: reconcile these 25 additional dated rows into the final accepted-as-is / modified-corrected / rejected taxonomy].

Concrete corrected/rejected examples:

- **Glossary mismatch:** AI user stories used `Unknown` and `SentToBiller` instead of `UNKNOWN` and `SENT_TO_BILLER`; FR-27 also moved `COMPLETED` to `REFUNDED`, contrary to the state machine. The answer was corrected after attaching the glossary.
- **Unrealistic state design:** AI proposed one State class per state. The team kept the State pattern but replaced it with one enum containing the eight states, avoiding eight nearly empty classes.
- **Wrong notification transaction handling:** the first proposal did not save notification state in its own transaction. The correction introduced `NotificationStore` with `REQUIRES_NEW` methods so a finished payment could not join or roll back with notification work.
- **Stubbed contacts:** AI proposed notification access through an accounts-adjacent stub. The team moved the contact port to `shared` and implemented it in `accounts`, preserving module boundaries.
- **Biller retry unsafe re-send:** AI proposed calling `pay()` again after UNKNOWN. The team required read-back via `BillerAdapter.status(reference)`; a biller that cannot answer leaves the payment UNKNOWN for reconciliation rather than risking a duplicate charge.
- **CI false diagnosis:** AI blamed stale/editor state or a missing dependency before the Maven log established the missing Rabbit class. It later put smoke-test properties in test resources, so the built image never received them; the correction moved the configuration to `src/main/resources`.

Lessons:

1. Verified generated reports and source state must replace illustrative/stale documentation.
2. Module boundaries and SQL ownership need executable enforcement plus periodic review.
3. AI output is useful for drafts, but every state name, transition, transaction boundary and failure guarantee requires repository evidence.
4. A timeout must not become a FAILED state or trigger a blind retry that can double-charge.
5. CI and deployment checks must validate the deployed artifact, not only the test JVM context.

## Final submission checklist

- [ ] [TODO: verify and replace the inconsistent official role matrix with one signed team table.]
- [x] Reran `mvnw.cmd clean verify`: 325 tests, 0 failures/errors/skips; 77.87% line coverage; 70% gate passed (2026-12-18 16:26:45 +02:00).
- [ ] [TODO: run HC-2 against an actual 12-second ElectroCo delay and document the result.]
- [ ] [TODO: run the on-demand 100/s load workflow for 60 seconds and paste all metrics.]
- [ ] [TODO: attach the final RabbitMQ broker smoke/e2e evidence.]
- [ ] [TODO: paste the submitted branch/tag `git diff --stat <base>...<change>` output.]
- [ ] [TODO: reconcile the prompt-log taxonomy for all dated entries.]
- [ ] Screenshot: successful CI `main` deployment or self-hosted runner result.
- [ ] Screenshot: `/actuator/health`, Swagger UI or API payment response.
- [ ] Screenshot: Docker Compose stack with PostgreSQL and RabbitMQ running.
- [ ] Screenshot: JaCoCo summary and Maven verify success.
- [ ] Screenshot: 8-minute demo flow if required by the course brief.

