# PayLink

A digital wallet and bill payment backend for Egypt: a customer tops up a wallet and pays
electricity, water, mobile and internet bills through one API, while the system keeps the money
safe when a biller is slow, a callback arrives twice, or a payment is left in UNKNOWN.

Java 21, Spring Boot, PostgreSQL, Maven. Hexagonal modular monolith.

## Run it (2 commands)

Needs Docker with Compose.

    cp .env.example .env
    docker compose up --build

The API is on http://localhost:8081, health on http://localhost:8081/actuator/health.
Swagger UI is on http://localhost:8081/swagger-ui.html and the raw document on
http://localhost:8081/v3/api-docs.
The mock billers run on ports 9081 (AquaCo), 9082 (ElectroCo) and 9083 (TopUpNet).

## Modules

Each module owns its data and talks to the others through a port, never through a class from
another module's internals. `ModuleBoundaryTest` enforces the rule: a new cross-module import
fails the build until the edge is recorded in `docs/design/architecture/architecture.md`
section 4.4.

| Module | Owns |
|---|---|
| accounts | registration, verification, blocking, wallets, ledger, refunds |
| catalog | billers, services, required input fields |
| billers | the three biller adapters (ElectroCo, AquaCo, TopUpNet) and the callback |
| fees | fee rules, promotions, agent commission |
| fraud | blocked accounts, single and daily limits, velocity |
| payments | the payment state machine, holds, idempotency, the UNKNOWN retry job |
| notifications | observers on payment events, SMS and push senders with retry |
| reconciliation | the settlement report and the UNKNOWN resolution port |
| shared | money, ids, events, the OpenAPI description |

## API

Full endpoint reference and examples: [docs/api.md](docs/api.md).

The API is versioned under `/api/v1` except the payments endpoints, which are still under
`/api/payments`. That is a known inconsistency, recorded here rather than quietly renamed,
because the smoke test and the demo script depend on the current path.

Admin endpoints take the acting account id in the `X-Actor` header. There is no authentication
yet: the header is trusted, which is the largest known gap in the project.

## Payment life cycle

Eight states and nine transitions (`docs/design/puml-designs/payment-state.puml`):
INITIATED, FUNDS_HELD, SENT_TO_BILLER, COMPLETED, FAILED, UNKNOWN, REJECTED, REFUNDED.

A biller that never answers leaves the payment in UNKNOWN, never FAILED, because the money may
already have moved. `UnknownPaymentRetryJob` asks the biller again one, five and fifteen minutes
after the payment became UNKNOWN; a biller that cannot read a payment back is not guessed at, and
the payment stays for reconciliation.

## Design patterns

One note per pattern, each with the problem, the code before, the AI prompt used, a critique of
the first answer and the final code:

| Pattern | Where | Note |
|---|---|---|
| State | payment transitions | [docs/patterns/state.md](docs/patterns/state.md) |
| Strategy | fee calculation | [docs/patterns/strategy-fees.md](docs/patterns/strategy-fees.md) |
| Chain of Responsibility | fraud checks | [docs/patterns/chain-fraud.md](docs/patterns/chain-fraud.md) |
| Adapter and Factory | biller integrations | [docs/patterns/adapter-factory-billers.md](docs/patterns/adapter-factory-billers.md) |
| Observer | notifications | [docs/patterns/observer-notifications.md](docs/patterns/observer-notifications.md) |
| Command | UNKNOWN payment retry | [docs/patterns/command.md](docs/patterns/command.md) |

## Tests

    ./mvnw verify

Runs the unit and integration tests, the Checkstyle pass and the JaCoCo coverage gate. The gate is
`jacoco.minimum` in `pom.xml` (0.60); the build currently reports about 65% line coverage, and the
remaining gap sits in the catalog and fees modules.

The test suite shares one database, so a test that counts rows must scope the query to data it
created. Two tests were failing for exactly that reason before they were scoped.

## Pipeline

On every push: build, lint (Checkstyle with `google_checks.xml`), all tests, coverage report,
image build, and an end-to-end job that starts Postgres, the three mock billers and the app, seeds
demo data, posts one payment and checks the answer.

On main: `scripts/deploy.sh` runs on the team laptop through a self-hosted runner, waits for
`/actuator/health`, and rolls back automatically if the app does not become healthy.

## Roll back

Every deploy saves the running image as `paylink-app:previous`. To go back:

    bash scripts/rollback.sh

## Known gaps

- No authentication. The `X-Actor` header is trusted, and the catalog admin endpoints do not even
  check that the account has the ADMIN role. The daily totals endpoint does.
- Checkstyle is bound to `verify` with `failsOnError`, which fails on a file it cannot parse, not
  on a style violation. Style problems are printed and the build continues.
- Coverage is below the 70% the plan asks for, and the gate is set to 0.60.
- The payments endpoints are not under `/api/v1` like the rest.

## Documentation

- `docs/requirements.md` and `docs/Requirements.pdf`: user stories and acceptance criteria.
- `docs/design/`: architecture, ADRs, glossary, stack decision, PlantUML sources and images.
- `docs/patterns/`: the six pattern notes.
- `docs/api.md`: the endpoint reference.
- `docs/prompt-log.md`: every AI prompt, including the answers that were wrong and what changed.
- `docs/CONTRIBUTING.md`: the branch, PR and review rules.

## Team

| Person | Role | Owns |
|---|---|---|
| 1 | Requirements and product | requirements, fees, fraud |
| 2 | Architecture | stack decision, glossary, architecture, diagrams, prompt log |
| 3 | Quality and DevOps | repository, Docker, CI, billers, the non-functional requirements |
| 4 | Data and integration | catalog, notifications, ER diagram, reconciliation report, final PDF |
