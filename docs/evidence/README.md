# Final submission evidence

## Test evidence

| Evidence | Verified result |
|---|---|
| Maven clean verify | `BUILD SUCCESS`; 328 tests; 0 failures, 0 errors, 0 skipped; 0 Checkstyle violations. |
| JaCoCo | 75% instruction coverage, 65% branch coverage and approximately 77.8% line coverage. The configured minimum is 70% line coverage at bundle level; the gate passed. |
| NFR-02 load test | 6,000/6,000 COMPLETED; 100 payments/sec for 60.01 seconds; 0 technical errors; p50 85 ms, p95 4,165 ms, p99 4,899 ms. |

### JaCoCo visual summary

The graphic below transcribes the totals visible in the supplied JaCoCo HTML screenshot. It is a summary graphic, not the original screenshot.

![JaCoCo coverage summary](jacoco-coverage-summary.svg)

### Linked execution evidence

- [NFR-02 workflow and run history](../../actions/workflows/load.yml)
- [PayLink CI run #435](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410919066) — 328 tests, JaCoCo gate, Docker build and strengthened smoke test passed.
- [End-to-end payment run #101](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410919051) — payment and ledger verification passed.

Swagger/Health and Docker Compose screenshots were reviewed in the conversation. Their original binary image files, along with the original Maven console screenshot and load-test screenshot, were not available as files to upload during this GitHub update; the verified results are recorded and linked above.
