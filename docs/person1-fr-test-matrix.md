# Person 1 assignment audit and test matrix

Audited against the official Student Brief, sections 2.6, 2.7, and 3.2-3.3,
and the Person 1 team assignment. Verification command: `./mvnw.cmd clean verify`
(263 tests, 0 failures, 0 errors, 0 skipped on 2026-12-18).

## Assigned functional requirements

| Requirement | Status | Evidence / problem | Follow-up |
| --- | --- | --- | --- |
| FR-1 Customer registration | Done | `AccountApplicationServiceTest` verifies BASIC registration, password hashing, wallet creation, duplicates, invalid password/roles; full verification passed. | None identified in this audit. |
| FR-6 Manage billers and services | Partial | `CatalogAdminService` and `AdminCatalogController` implement create, edit, enable/disable, field replacement and audit calls. Existing catalog tests cover active/disabled domain queries and service amount boundaries, but not persistence CRUD, admin authorization, controller behavior, or audit records. | Add catalog admin service/controller integration coverage. |
| FR-7 View catalog and required fields | Partial | `CatalogQueryService` and `CatalogController` provide customer catalog queries; `BillerCatalogTest` and `BillerCatalogServiceTest` cover active/inactive domain filtering. Required-field API and persistence response are not directly tested. | Add query/API integration coverage for billers, services, and required fields. |
| FR-16 Fee calculation | Done | `FeeStrategiesTest`, `FeeCalculationAdapterTest`, and `FeePromotionIntegrationTest` cover fixed, percentage/minimum, tiered threshold, and active promotion behavior. Full verification passed. | None identified for the stated fee rules. |
| FR-17 Agent payments and commission | Partial | `AgentCommissionEventListenerTest` verifies 40% credit once on completion. `PayCommand` has no agent field and `PaymentService` persists `agent_account_id` as null, so the public payment flow cannot identify the agent. | Person 2 must expose the agent identity through the payment contract; then add an end-to-end test. |
| FR-18 Single and daily limits | Partial | `FraudRulesIntegrationTest` covers the 5/10,000 EGP single bounds and the BASIC daily limit. The VERIFIED 30,000 EGP boundary is not covered by an integration test. | Add VERIFIED boundary coverage. |
| FR-19 Velocity rule | Done | `FraudRulesIntegrationTest.blocksAfterMoreThanFivePaymentsWithinSixtySecondsForTenMinutes` verifies block reason and duration. Full verification passed. |
| FR-21 Block/unblock account | Partial | `AccountApplicationServiceTest` verifies a support user can block/unblock with a reason and rejects invalid actor/reason cases. Admin authorization and API-level behavior are not directly covered. | Add admin and controller authorization tests. |
| FR-24 Editable fees and limits | Partial | `FeeConfigurationService` and `FeeConfigurationController` implement fee/promotion/limit updates with admin checks and audit calls. `PersonOneSeedDataMigrationTest` verifies seeded defaults, but update/authorization/audit behavior has no direct service/controller test. | Add configuration update and rejection tests. |
| FR-25 Audit log | Partial | Registration, verification, top-up, holds/capture, velocity block, and commission paths have audit assertions or calls. Catalog and configuration admin actions call the audit service, but their persistence and failure behavior are not integration-tested. | Add audit persistence assertions across admin operations and all money-movement paths. |

## Hard cases and numbering

The official brief defines eight hard cases in section 2.7, numbered 1-8. The
Person 1 task text lists HC-16, HC-17, HC-18, HC-19, HC-21, HC-24, and HC-25,
which do not exist in that section. The team screenshot uses the same numbers
without defining a separate hard-case list. They cannot be treated as official
hard-case IDs without a team clarification.

| Official case | Outcome | Evidence / ownership |
| --- | --- | --- |
| HC-4: simultaneous payments, balance covers one | Pass | `WalletPortConcurrencyTest.twoSimultaneousHoldsCannotSpendTheSameBalanceTwice`; validates one hold succeeds and wallet does not go negative. |
| HC-1, HC-2, HC-3, HC-5, HC-6, HC-7, HC-8 | Not Person 1 hard-case ownership in the official brief | These cover idempotent payment, biller timeout, AquaCo refusal, notification outage, duplicate callback, reconciliation mismatch, and adding a biller. They are owned by payment, integration, or notification/reconciliation work. Their project tests must be tracked by those owners. |

## Patterns, quality, and remaining evidence

| Area | Status | Evidence / problem | Follow-up |
| --- | --- | --- | --- |
| Strategy (fees) | Correct | Fee rules select fixed, percentage, and tiered strategies in `FeeCalculationAdapter`; strategy note is in `docs/patterns/strategy.md`. | None identified. |
| Chain of Responsibility (fraud) | Correct | `FraudChain` stops on the first refusal; rule order is explicit. `FraudChainTest` and integration tests pass; note is in `docs/patterns/chain-of-responsibility.md`. | None identified. |
| Wallet concurrency and ledger | Correct for tested scenarios | Wallet operations lock persisted wallet state, append ledger records, and concurrency test prevents two holds spending the same funds. Audit assertions cover tested movements. | Expand end-to-end coverage for top-up/refund and audit transaction rollback. |
| Hexagonal boundaries | Partial | Accounts domain types are separate from Spring/JPA; application services depend on ports. Fees and fraud adapters use JDBC/Spring, as expected for infrastructure. No automated architecture rule was found in the repository. | Run or add an architecture boundary check if required by the course; no boundary violation confirmed in this audit. |
| TDD history | Missing evidence | Existing commit history does not show three failing-test → implementation → cleanup sequences for this work. | Do not reconstruct or claim this sequence after the fact; preserve actual history. |
| Coverage | Partial | Combined line coverage for accounts domain, fees, and fraud was 70.98% (296/417). Project JaCoCo minimum is configured to 0%, so the build does not enforce the assignment's 70% domain-only threshold. | Define and enforce the domain-only coverage rule in CI. |
| Build quality | Pass with warnings | `clean verify` passes; Checkstyle reports zero violations. Existing logs include dependency metadata 401 warnings and indentation warnings in `SettlementFileReceived.java`. | Investigate warnings with the owning team; they did not fail this build. |
