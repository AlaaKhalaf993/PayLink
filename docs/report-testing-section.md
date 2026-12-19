## Testing and coverage

The backend is covered by an automated test suite that runs as part of the Maven build. The final local `mvn clean verify` completed with `BUILD SUCCESS`: 328 tests executed with 0 failures, 0 errors and 0 skipped, and Checkstyle reported 0 violations.

![Automated test results](evidence/maven-tests-results.jpeg)

![Maven verify BUILD SUCCESS](evidence/maven-verify-success.jpeg)

JaCoCo enforces the coverage gate at bundle level with a configured minimum of 70% line coverage. The final build reached 75% instruction coverage and 65% branch coverage, and all configured coverage checks were met.

![JaCoCo coverage summary](evidence/jacoco-coverage.jpeg)

## Performance verification

The NFR-02 requirement is verified by a load test that runs in GitHub Actions through `load.yml`. The final run submitted 6,000 payments at a target of 100 payments per second across 1,200 accounts. All 6,000 payments completed, throughput held at 100.0 payments per second for 60.01 seconds, and no technical errors were recorded. Latency was p50 85 ms, p95 4,165 ms and p99 4,899 ms.

![NFR-02 load test](evidence/actions-load-test.jpeg)

## Deployment verification

The service was deployed with Docker Compose and verified through its health endpoint and the Swagger UI.

![Actuator health](evidence/actuator-health.jpeg)

![Docker Compose services](evidence/docker-compose-ps.jpeg)

![Swagger UI](evidence/swagger-api.jpeg)

An end-to-end payment was executed through `POST /api/payments` against the running stack and returned a successful response.

![Payment success](evidence/swagger-payment-success.jpeg)
