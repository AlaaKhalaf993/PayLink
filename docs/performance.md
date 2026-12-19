# Performance test (NFR-02)

NFR-02 asks for 100 payments per second for one minute against the mock billers, which is about
6000 payments, with the measured throughput and the results kept in the report.

## What runs

- `scripts/load/load-seed.sql` creates 1200 verified customers, each with one wallet holding
  500.00 EGP. Five payments of 12.50 per customer fit inside that balance, inside the 20000.00
  daily limit, and inside the velocity rule, which blocks an account after five payments in
  sixty seconds. The count is not decoration: with 200 customers the first run answered 1000
  COMPLETED and 5000 REJECTED, because each customer hit the velocity block after its fifth
  payment.
- `scripts/load/PaymentLoadTest.java` is the load generator. It is one file with no dependencies,
  run directly by Java 21. It schedules the requests on a fixed clock, sends them from virtual
  threads, and reports the outcomes, the achieved throughput and the p50, p95 and p99 latency. It
  exits with 0 only when at least 95% of the payments reach COMPLETED and the achieved throughput
  is at least 95% of the target.
- `scripts/load/run-load-test.sh` applies the seed and runs the generator against a local stack.

## Running it in CI (recommended)

`.github/workflows/load.yml` runs on demand. In GitHub: Actions, then "NFR-02 load test", then
"Run workflow". It starts Postgres, the three mock billers and the application, loads the
load-test customers, runs the generator and prints the numbers into the job summary.

The run takes about four minutes, and it is not part of the pull-request checks, so a load run
never blocks a merge.

## Running it locally

The stack has to be up first:

    cp .env.example .env
    docker compose up --build
    bash scripts/wait-healthy.sh

Then:

    bash scripts/load/run-load-test.sh

Optional arguments, in order: base URL, payments per second, seconds, number of accounts.

    bash scripts/load/run-load-test.sh http://localhost:8081 100 60 1200

The generator can also be run on its own against any environment, without Docker:

    java scripts/load/PaymentLoadTest.java http://localhost:8081 100 60 1200

## What the numbers mean

- Outcomes: every payment should answer `200 COMPLETED`. A `200 UNKNOWN` means the mock biller did
  not answer inside the timeout, which is a real signal, not a test bug. A `200 REJECTED` means the
  payment was refused before it reached the biller: the wallet, the limits, the velocity rule or
  the amount. A run with many REJECTED is a run that measured the refusal path, not the payment.
- Throughput: the target is 100 payments per second. Below that, the generator could not keep its
  own schedule, and the report says so instead of rounding up.
- Latency: the time from sending the request to reading the answer, in milliseconds, for the whole
  payment call including the biller round trip.

## Results

| Run | Payments sent | COMPLETED | Other outcomes | Throughput | p50 / p95 / p99 |
|---|---:|---:|---|---:|---|
| Baseline, run #503897 | 6,000 | 0 | 6,000 timeouts | 16.4/s | 29,999 / 30,000 / 30,000 ms |
| Pool-size experiment, run #504101 | 6,000 | 0 | 573 HTTP 500 NO_STATUS; 5,427 timeouts | 16.5/s | 29,999 / 30,000 / 30,001 ms |
| Corrective code, PR #101 | not measured | not measured | fresh NFR-02 run required | not measured | not measured |

The first two rows are historical failed experiments, not acceptance results. Run #504101 took 362.54 seconds and reported Hikari at 30 active connections with 200 waiting; the fixture also used an invalid ElectroCo meter and burst-grouped requests. PR #101 (merged into main as `8475dfa7`) corrects the meter to M-1, distributes requests round-robin over 200 wallets, disables Open EntityManager in View and disables SQL logging by default. Its CI verification passed on retry (attempt 2) on 2026-12-19, but that is not a performance measurement. A fresh manual NFR-02 run against merged main commit `8475dfa7` is still required. NFR-02 remains **NOT MET** until that run reaches the stated threshold.

The first attempt is worth keeping in the record: with 200 customers it answered 1000 COMPLETED
and 5000 REJECTED at a correct 100 payments per second, and the run failed on the outcome count,
not on the throughput.

## Why the load test seeds its own customers

The demo customer from `scripts/demo-seed.sql` holds 2000.00 EGP and the daily limit for a
verified account is 20000.00. One customer can therefore carry about 11 payments of 182.50, not
6000. The load seed creates separate customers for the test instead of raising the limits, because
raising a limit to make a test pass measures the test, not the system.
