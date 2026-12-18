# PayLink Phase 2 — final delivery checklist

**Snapshot reviewed:** 2026-12-18  
**Repository:** `AlaaKhalaf993/PayLink`  
**Purpose:** distinguish repository evidence from actions that still require a local runner, a measured result, or team confirmation. Do not mark a task complete from the presence of a file alone.

## Verified from GitHub and local evidence supplied by the team

- [x] Six documented patterns are present in `docs/patterns/`, exceeding the five-pattern requirement.
- [x] Biller pattern note was reported merged in PR #86; verify the note in the current tree before submission.
- [x] TDD evidence for AquaCo, ElectroCo and TopUpNet was reported merged in PR #88. The evidence includes Red/Green/Refactor commit references; retain the commit links in the report.
- [x] Local `mvnw.cmd clean verify` completed successfully on 2026-12-18. The supplied report records 325 tests / 67 suites, zero failures/errors/skips, 77.87% line coverage, and a configured 70% JaCoCo minimum.
- [x] GitHub Actions run 394 on commit `638185e6`: build-and-test, Docker image build and full Compose smoke test succeeded. The conditional deploy job was skipped.
- [x] GitHub Actions end-to-end payment run 82 on commit `638185e6` succeeded.
- [x] RabbitMQ on the local stack responded to diagnostics; payment/settlement/dead-letter exchanges existed; three primary queues each had one consumer and zero ready/unacknowledged messages at the inspection time.
- [x] Docker Compose local stack was reported running with the app and PostgreSQL healthy and the three mock billers plus RabbitMQ running.

## Still requires evidence or manual action

### 1. ElectroCo HC-2 full payment/hold test
- [ ] Review and merge PR #90 only after the latest CI checks are complete and successful.
- [ ] The 12-second mock-delay adapter test proves a real 10-second timeout returns UNKNOWN.
- [ ] Add/run an integration-level payment test proving the wallet hold remains in place and available balance is not restored after UNKNOWN.
- [ ] Save the test output and link the commit/PR in the report.

### 2. RabbitMQ event delivery
- [ ] Run a payment using the documented demo seed and API request in `docs/api.md`.
- [ ] Capture application logs showing event publication and consumer logs showing Fees and Notifications handling.
- [ ] Check queues and DLQs after the payment; record message counts and consumer outcome.
- [ ] Do not claim end-to-end event processing based only on exchange/queue existence.

### 3. NFR-02 load test
- [ ] Run GitHub Actions workflow `.github/workflows/load.yml` on `main` with 100 payments/sec, 60 seconds, 200 accounts.
- [ ] Save the workflow run URL and artifact.
- [ ] Copy the actual sent/completed counts, achieved throughput and p50/p95/p99 into `docs/performance.md` and the final report. Do not fill measured cells before a successful run.

### 4. Deployment and rollback
- [ ] Confirm a self-hosted runner is online and configured for the repository.
- [ ] Configure repository variable `DEPLOY_ENABLED=true` only when the runner and local deployment host are ready.
- [ ] Run the main-branch deploy workflow and save evidence of the health check.
- [ ] Test rollback deliberately in a safe demo environment and save the result. Do not test rollback against a production database.
- [ ] Explain that image rollback does not reverse database migrations.

### 5. AWS cost estimate
- [ ] Recheck EC2, EBS, RDS, Fargate, ALB, NAT and public IPv4 prices in AWS Pricing Calculator / official AWS pricing pages for the selected region and date.
- [ ] Record assumptions, region, hours/month, data transfer, backups, taxes and exclusions.
- [ ] Keep the current approximate comparison clearly labelled as an estimate until verified.

### 6. Documentation and team sign-off
- [ ] Confirm official team names and ownership with all members; reconcile `README.md`, `docs/design/ownership.md` and the final report.
- [ ] Review ADR status against the implementation, including broker delivery guarantees, deduplication and the lack of a transactional outbox if still applicable.
- [ ] Re-run CI after documentation changes and use the resulting artifact for final coverage/test counts.
- [ ] Produce the final report PDF (maximum 15 pages) from verified evidence.
- [ ] Record the 8-minute demo: successful bill payment, failed/refunded payment, and CI/deployment demonstration.
- [ ] Create and push the `final` tag only after PRs are merged, all required workflows pass, and the report/demo are approved.

## Known limitations to disclose

- The current API trusts `X-Actor`; authentication/authorization is incomplete. Do not present the system as production-ready for real funds.
- Payments routes are not consistently versioned under `/api/v1`.
- Module-boundary violations/read-only SQL exceptions are documented in the architecture notes.
- A skipped deploy job is not a successful deployment.
- A passing local build or successful CI build does not prove the load target or the RabbitMQ consumer business effects.

## Evidence links

- [Repository](https://github.com/AlaaKhalaf993/PayLink)
- [PR #86 — Biller pattern note](https://github.com/AlaaKhalaf993/PayLink/pull/86)
- [PR #88 — TDD evidence](https://github.com/AlaaKhalaf993/PayLink/pull/88)
- [PR #90 — ElectroCo 12-second delay test](https://github.com/AlaaKhalaf993/PayLink/pull/90)
- [GitHub Actions](https://github.com/AlaaKhalaf993/PayLink/actions)
- [Load-test workflow](https://github.com/AlaaKhalaf993/PayLink/actions/workflows/load.yml)
