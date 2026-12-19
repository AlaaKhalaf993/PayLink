# PayLink — Year Work Project Final Report

## 1. Overview and Official Roles

### Project overview

PayLink is a Java 21 and Spring Boot 4.2 digital-wallet and bill-payment backend for Egypt. It supports customer and agent wallet operations, biller catalog lookup and payment, fee and fraud rules, notifications, reconciliation and refunds. PostgreSQL 17 is the primary database; Maven is the build tool; Docker Compose provides the local stack; JaCoCo and Checkstyle are integrated into `mvn verify`; GitHub Actions provides CI/CD. The documented architecture is a hexagonal modular monolith.

Core modules: `accounts`, `catalog`, `billers`, `fees`, `fraud`, `payments`, `notifications`, `reconciliation`, and shared `shared`/cross-cutting audit code.

### Official team roles and contributions

The team confirmed the following official name, student-ID and role mapping for the final report. This table is the single source of truth for the team contribution section. Representative implementation commits and the distinction between agreed ownership and GitHub authorship are recorded in [docs/team-contribution-audit.md](team-contribution-audit.md).

| Person | Student ID | Official name | Official role |
| --- | --- | --- | --- |
| 1 | 20242049 | Alaa Khalaf AbdElmotamed | Wallet & Product Lead |
| 2 | 20240290 | Abdelrahman Ahmed Ashry | Payments & Quality / DevOps Lead |
| 3 | 20240274 | Shaza Mosad Abdelrahman | Billers & Infra Lead |
| 4 | 20240581 | Mariam Mohamed Ali | Architecture & Events Lead |

#### Contribution summary

| Team member | Main implementation and ownership areas |
| --- | --- |
| Alaa Khalaf AbdElmotamed — Wallet & Product Lead | Accounts/wallet, ledger, holds, top-ups and reversal; fixed/percentage/tiered fees, promotions and agent commission; fraud chain, catalog and audit log. Assigned case/requirement IDs shown in the team sheet: 4, 7, 16, 17, 18, 19, 21, 24 and 25. Related patterns: Strategy and Chain of Responsibility. Also coordinates final-report assembly, demo scenarios/recording preparation and tracking open decisions D-09 through D-18 before implementation. |
| Abdelrahman Ahmed Ashry — Payments & Quality / DevOps Lead | Payment state machine (8 states/9 transitions), orchestration, idempotency, refund requests and UNKNOWN retries/Command. Assigned case/requirement IDs shown in the team sheet: 1 (idempotency), 3 (AquaCo refusal), 13, 20, 27 and 28. Owns GitHub Actions build/lint/tests, JaCoCo >70% gate, image build, main deployment health-check/rollback pipeline, NFR-02 load test (100 payments/sec target), TDD/commit evidence, README/PR rules, 20+ API endpoints and OpenAPI. Related patterns: State and Command. |
| Shaza Mosad Abdelrahman — Billers & Infra Lead | Initial Maven/pom skeleton, Flyway V1 from the ER, shared Money/package structure, Dockerfiles and Compose; ElectroCo/AquaCo/TopUpNet adapters (NetCo optional), three failure-capable mocks, callbacks, timeout and settlement parsing. Assigned case IDs shown in the team sheet: 2 (ElectroCo 12-second response), 6 (duplicate callback) and 8 (new biller). Owns ElectroCo v2 change request/diff-stat and the one-page deployment comparison. Related pattern: Adapter and Factory. |
| Mariam Mohamed Ali — Architecture & Events Lead | Architecture/module boundaries; notifications (SMS/email templates and push, retry x3), RabbitMQ in Compose/event-driven integration, settlement reconciliation and difference reports. Assigned case/requirement IDs shown in the team sheet: 5 (notification retries), 7 (settlement discrepancy), 23 and 26. Owns the three ADRs (architecture style, module communication and data ownership), performance/availability/modifiability analysis, ownership table, pattern folders and module/sequence diagrams. Related pattern: Observer. |

Person 1 coordinates final-report assembly, demo scenarios and tracking open decisions 09-D through 18-D. Recording the demo and final sign-off remain team-level deliverables; individual module ownership remains as listed above.

### Final demo recording

Final project demo: [PayLink Demo Google Drive folder](https://drive.google.com/drive/folders/1qSJE81PbA4iqpZ9Pe1HpS_1b3hZx69e0?usp=sharing).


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

RabbitMQ configuration and consumer classes are present. The first inspected smoke run (#430) exposed two defects: its request used `meter-1` although the ElectroCo mock accepts `M-1`, and Jackson serialized the derived `isFailure()` helper as an unexpected `failure` property. Both consumers rejected the event and no notification row was stored; the old workflow still reported success because it did not assert the payment status or notification count. PR #99 fixed the JSON contract with `@JsonIgnore`, added a serialization round-trip regression test, used the valid mock meter, and made the smoke test assert `COMPLETED` plus a persisted notification. It was merged to `main` as commit `562ab1c`. **Verified after the fix:** CI run #435 completed the payment as `COMPLETED`, found 1 notification row, and logged the SMS sender handling the completed payment. This is direct RabbitMQ broker-path evidence, not just proof that the broker container started.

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

A local `mvnw.cmd clean verify` completed successfully on 2026-12-18 at 16:26:45 (+02:00); its Surefire reports contain 325 tests across 67 suites, with 0 failures, 0 errors and 0 skipped tests. That local run's JaCoCo CSV totals are 1,974 covered lines and 561 missed lines, for **77.87% line coverage** (`1974 / (1974 + 561)`). Separately, GitHub Actions run [PayLink CI #424](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50402159193), on `main` commit `510ba0e50b069542c885eb79cd463d57a2651690` (2026-12-18), independently confirms **327 tests, 0 failures, 0 errors and 0 skipped**, `BUILD SUCCESS`, 0 Checkstyle violations, and that all JaCoCo coverage checks were met. The CI log does not expose the exact percentage in its plain-text output; use the attached `coverage-report` artifact for the precise CI percentage rather than assuming it is identical to the local 77.87%. The Maven gate is configured at 70% (`jacoco.minimum` in `pom.xml`). Checkstyle reports 0 violations, but the log contains warnings about missing Javadoc; describe this as a passing build with warnings, not a warning-free build. The CI run also uploaded `test-reports` and `coverage-report` artifacts.

The README's dated local coverage statement and 70% configured gate are retained as separate evidence; later CI summaries are cited independently and are not treated as identical percentage measurements. The earlier Maven-cache lock issue is resolved for this successful run.

### Hard cases

| HC   | Case                               | How tested                                                                                                                                          | Status/result                                                                 |
| ---- | ---------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| HC-1 | Duplicate payment request          | `PaymentServiceTest.sameRequestTwiceMakesOnePayment`                                                                                                | PASS                                                                          |
| HC-2 | ElectroCo answers after 12 seconds | `PaymentUnknownWithRealDelayTest.aBillerAnsweringAfterTwelveSecondsLeavesTheMoneyHeld` — real `ElectroCoAdapter` call to a local HTTP server that responds after 12 seconds; production timeout is 10 seconds | PASS — payment becomes `UNKNOWN`; hold remains; neither release nor capture occurs |
| HC-3 | AquaCo refuses                     | `AquaCoAdapterTest.errorCodeMeansRefused`                                                                                                           | PASS                                                                          |
| HC-4 | Two simultaneous wallet payments   | `WalletPortConcurrencyTest.twoSimultaneousHoldsCannotSpendTheSameBalanceTwice`                                                                      | PASS                                                                          |
| HC-5 | SMS provider unavailable           | `NotificationDispatcherTest.marksNotificationUndeliveredAfterThreeRetriesWhenProviderIsDown`                                                        | PASS                                                                          |
| HC-6 | Duplicate TopUpNet callback        | `PaymentServiceTest.duplicateCallbackIsAppliedOnce`; `TopUpNetCallbackHandlerTest.aRepeatedCallbackIsPassedOnEveryTimeAndPaymentsDecidesToIgnoreIt` | PASS                                                                          |
| HC-7 | Settlement lists a failed payment  | `ReconciliationServiceTest.aFailedPaymentListedInTheFileIsFlaggedForReview`                                                                         | PASS                                                                          |
| HC-8 | Add a new biller                   | `NewBillerTest.aNewBillerIsAddedByRegisteringOneMoreAdapter`                                                                                        | PASS                                                                          |

### Load test

`docs/performance.md` defines NFR-02 as 100 payments/second for 60 seconds, about 6,000 payments. The seed creates 200 verified accounts with 500 EGP wallets, and the Java 21 virtual-thread generator reports outcome count, throughput and p50/p95/p99 latency. It passes only if at least 95% reach COMPLETED and achieved throughput is at least 95% of target.

| Run | Configuration / validity | Outcomes | Throughput | p50 / p95 / p99 |
| --- | --- | --- | --- | --- |
| Baseline [#503897](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50389731473) | Pool 10; original fixture | 6,000 HTTP timeouts; 0 COMPLETED | 16.4/s | 29,999 / 30,000 / 30,000 ms |
| Pool-size experiment [#504101](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410181767) | Pool 30; fixture still invalid and burst-grouped | 573 HTTP 500 `NO_STATUS`; 5,427 `HttpTimeoutException`; 0 COMPLETED | 16.5/s | 29,999 / 30,000 / 30,001 ms |

**Recorded baseline:** [NFR-02 GitHub Actions run 50389731473](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50389731473), executed against `main` commit `1175a3a44d60687264527affc91d1dd0ce2c057b` on 2026-12-18. PostgreSQL, all three mock billers, application startup and the 200-account seed succeeded. The load generator reported `ERROR HttpTimeoutException 6000`, elapsed time 364.98 s, and failed NFR-02.

**Pool-size experiment:** [run 50410181767](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410181767), on commit `280cc2c04fb784100423973eee5ca046cfc5719c`, also failed. Its uploaded log reports 6,000 attempts, 573 `500 NO_STATUS`, 5,427 `HttpTimeoutException`, elapsed 362.54 s, 16.5 payments/s, p50 29,999 ms, p95 30,000 ms and p99 30,001 ms. Hikari reached `total=30, active=30, idle=0, waiting=200`; acquisition timed out after 10 seconds. Leak detection triggered after 20 seconds. Startup also logged that `spring.jpa.open-in-view` was enabled by default. The leak stack originates at the JPA transaction opened for `JdbcPaymentRepository.save`; the payment flow then performs synchronous biller HTTP work. This makes request-scoped EntityManager/connection retention the primary hypothesis, but only the corrected rerun can validate it.

**Test-fixture defects found in run #2:** the generator sent `billerAccountRef=meter-load`, which the ElectroCo mock does not recognize (it supports `M-1` and `M-2`), and grouped 30 consecutive requests onto each wallet instead of spreading them across the 200 accounts. These defects can cause `UNKNOWN` outcomes and artificial wallet-lock bursts, so run #2 is diagnostic evidence, not a valid acceptance run.

**Corrective performance change:** PR #101 (`fix/load-test-db-pool`) was merged into `main` as commit `8475dfa7` on 2026-12-19. It disables Open EntityManager in View, disables SQL logging by default, uses valid meter `M-1`, and distributes requests round-robin across the 200 seeded wallets. A fresh NFR-02 measurement against merged `main` commit `8475dfa7` is still required; ordinary CI success is not a load-test pass.

**Latest Docker/CI verification on the final-report branch:** commit `143cc597` changed the Docker build stage to use the Maven executable already present in `maven:3.9-eclipse-temurin-21`, avoiding a second Maven Wrapper distribution download inside Docker. PayLink CI push run [#490](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473191389) and PR run [#491](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194775) both completed successfully: build-and-test, Docker image build and full Compose smoke test all passed. The PR CI log records 328 tests, 0 failures, 0 errors and 0 skipped; 0 Checkstyle violations; JaCoCo gate passed; `BUILD SUCCESS`. End-to-end payment run [#123](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194782) also passed, including inquiry, payment and ledger verification. Deployment was skipped, so these runs do not prove deployment/rollback or NFR-02 acceptance.

**Conclusion:** NFR-02 remains **not met**. Neither pool-size experiment passed; do not claim otherwise.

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

The submitted ElectroCo v2 change is represented by the merged implementation commit `05bfa029` (PR #33). The three-file diff-stat above is the recorded change evidence; the PR and commit history are linked in `docs/team-contribution-audit.md`.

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

These are literal labels recorded in the prompt log, not a forced quality score: 42 Accepted, 53 Fixed, 1 Rejected, 3 Wrong, 21 Applied, 1 Deferred and 2 Sent/Incomplete/malformed-other. The log preserves the original wording because “Applied” does not say whether the answer was accepted unchanged, and “Wrong” describes an answer rather than the final disposition. The report therefore does not silently reclassify those 25 rows.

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

- [x] Official role matrix: names, student IDs and roles verified against the team's confirmed list (four members).
- [x] Local `mvnw.cmd clean verify`: 325 tests, 0 failures/errors/skips; 77.87% line coverage; 70% gate passed (2026-12-18 16:26:45 +02:00).
- [x] GitHub Actions `main` CI: 327 tests, 0 failures/errors/skips; JaCoCo gate passed; Checkstyle 0 violations; image build and smoke-test passed (run #424).
- [x] HC-2 real-delay test: `PaymentUnknownWithRealDelayTest` passed in CI run #430; test duration 12.16 seconds; the 10-second biller timeout leaves payment `UNKNOWN` and preserves the wallet hold.
- [x] Ran two on-demand NFR-02 experiments (#503897 and #504101); both failed. Run #504101 on pool size 30 recorded 573 HTTP 500 responses, 5,427 timeouts, 16.5 payments/s, Hikari 30/30 active and 200 waiting, plus leak-detection warnings. The corrective code was merged as `8475dfa7`; a fresh manual NFR-02 run against that main commit is still required.
- [x] RabbitMQ business-effect evidence: CI run #435 on PR #99 completed a payment as COMPLETED, persisted one notification row and logged the SMS sender handling the event.
- [x] ElectroCo v2 diff-stat recorded above for implementation commit `05bfa029` (PR #33).
- [x] Prompt-log labels are counted literally and ambiguous labels are explicitly left unclassified rather than guessed.
- [x] CI evidence: [PayLink CI run #435](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410919066) on PR #99 — 328 tests, 0 failures/errors/skips, Checkstyle 0 violations, JaCoCo gate passed, Docker image build passed, and the strengthened RabbitMQ smoke test passed; deployment was skipped. The smoke log confirms a `COMPLETED` payment, 1 persisted notification row, and SMS sender handling. Test and coverage artifacts were uploaded.
- [x] Latest Dockerfile verification on this report branch: [CI push #490](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473191389) and [CI PR #491](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194775) passed build/test, Docker image build and Compose smoke test; PR run recorded 328 tests with no failures/errors/skips, 0 Checkstyle violations and JaCoCo gate passed. [End-to-end payment #123](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194782) passed inquiry, payment and ledger verification. Deployment remained skipped.
- [ ] Screenshot: `/actuator/health`, Swagger UI or API payment response.
- [ ] Screenshot: Docker Compose stack with PostgreSQL and RabbitMQ running.
- [ ] Screenshot: JaCoCo summary and Maven verify success.
- [ ] Screenshot: 8-minute demo flow if required by the course brief.

