# PayLink

A digital wallet and bill payment platform that enables users to securely pay electricity, water,
mobile and internet bills. Built with reliable payment processing, idempotency and biller integration.

## Run it (2 commands)

Needs Docker with Compose.

```bash
cp .env.example .env
docker compose up --build
```

The API is on http://localhost:8081, health on http://localhost:8081/actuator/health.
The mock billers run on ports 9081 (AquaCo), 9082 (ElectroCo) and 9083 (TopUpNet).

## Roll back

Every deploy saves the running image as `paylink-app:previous`. To go back:

```bash
bash scripts/rollback.sh
```

## Pipeline

On every push: build, lint (Checkstyle), all tests, coverage report (JaCoCo), image build and a
smoke test that starts the whole stack and waits for the health check.
On `main`: `scripts/deploy.sh` runs on the team laptop (self-hosted runner), waits for
`/actuator/health`, and rolls back automatically if the app does not become healthy.

## Tests

```bash
./mvnw verify
```