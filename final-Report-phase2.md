# PayLink — the five discussion questions, answered four times

Four separate sets. Each person answers all five questions from their own part of the repo, so the four sets are not copies of each other.

---

# Mariam Mohamed Ali

*Person 4 — Architecture & Events Lead: notifications, reconciliation, ADRs, module map, broker topology.*

## Q1. Pick one design pattern your team used: where is it, what does it solve, what would be worse without it?

We used Observer for notifications. It is `NotificationObserver` in `com.paylink.notifications`, and it listens to `PaymentEvent` from `com.paylink.shared`. The method is annotated `@TransactionalEventListener(phase = AFTER_COMMIT)`, so the SMS is only attempted after the payment row is committed.

The problem it solves is that a payment must never depend on an SMS provider. The observer catches its own failures, retries three times with a short pause, and then marks the notification `UNDELIVERED`. It never throws back into the payment.

Without it, `PaymentService` would call the senders inline. Then a provider that times out takes down a payment whose money has already moved, and the payment tests would need a fake SMS provider. The observer also gives us the seam where the broker plugs in later without touching payments.

## Q2. ElectroCo does not answer within 10 seconds. What does the code do, step by step? Which states? What happens to the customer's money?

The payment ends up `UNKNOWN`, and that is where my part starts. `UNKNOWN` is not a failure, it is "we do not know", so nothing is refunded automatically.

`UnknownPaymentRetryJob` runs every minute and re-asks the biller about the original reference at 1, 5 and 15 minutes. If the biller answers, the payment is settled from that answer.

If the biller still says nothing, the payment is left for reconciliation: the settlement file is matched per biller, and a line that says settled with the same amount confirms the payment; a line that says failed, or a different amount, is recorded as a difference instead. Anything still unknown after that is settled by support.

## Q3. Which broker or event bus did you use? Which events, who receives them, why not handled straight away, and what if the receiver crashes?

We used RabbitMQ, behind one property, `paylink.broker.enabled`. When it is false the same events travel as Spring application events, so the transport is a detail.

The topology is in `RabbitTopologyConfig`: an exchange `paylink.payments` with routing key `payment.status.changed`, fanning out to a notifications queue and a fees queue, and an exchange `paylink.settlements` for `SettlementFileReceived` into the reconciliation queue. Every queue has a dead-letter queue on `paylink.dlx`.

They are not handled in the request because the payment must not wait for an SMS or fail because of one. The event is published after the commit, so a consumer never sees a payment that was rolled back.

## Q4. What does the pipeline do on every push, what extra on main, how do you check health, how do you roll back?

On every push the build runs the whole test suite, Checkstyle, and the JaCoCo gate at 70% line coverage. The coverage number is not a claim in a report, it fails the build.

The smoke test is what I care about most: it starts the stack, seeds data, posts one payment, and fails unless the answer is `COMPLETED` and at least one notification row exists. That proves my module actually ran in a real container, not only in a unit test.

The e2e workflow goes further on main: inquiry, then payment, then the ledger rows.

## Q5. One AI answer you had to fix: what did it suggest, what was wrong, how did you find out, what changed?

I asked for the broker wiring and the AI told me to add `spring-boot-starter-amqp`. The build then failed on a missing `spring-rabbit` class, and the AI blamed a stale editor index, then a missing dependency.

The real cause was the version: we are on Spring Boot 4.2, where `spring-boot-starter-amqp` no longer pulls `spring-rabbit`. The fix was `spring-boot-starter-rabbitmq`.

Then it got the health indicator right but wrote the two lines into `src/test/resources`, so the image never had them and CI stayed red. I found it by reading the compose healthcheck and the container log myself.

What changed: the starter in `pom.xml`, and `management.health.rabbit.enabled=${paylink.broker.enabled}` in `src/main/resources/application.properties`. The rule I took: anything the running image needs goes in `src/main/resources`.

---

# Shaza Morad

*Billers and catalog: the three integrations, their protocols, the mock servers.*

## Q1. Pick one design pattern your team used: where is it, what does it solve, what would be worse without it?

The billers module is Adapter plus Factory. `BillerAdapter` is the port with `inquire` and `pay`, and `BillerAdapters` is the factory that maps a `BillerId` to the right implementation using `BillerConfig`.

Each biller speaks a different protocol: ElectroCo is REST/JSON with amounts in piasters and an HMAC signature, AquaCo is SOAP-style XML with result codes, TopUpNet is JSON and asynchronous. The adapters hide all of that behind one interface, so `PaymentService` never sees a protocol.

Without it the payment code would contain three different wire formats, and adding a fourth biller would mean editing the payment service instead of adding one class. That is exactly what the ElectroCo v2 change proved: the change stayed inside `billers/electroco`.

## Q2. ElectroCo does not answer within 10 seconds. What does the code do, step by step? Which states? What happens to the customer's money?

The 10 seconds is not hard-coded. It is `paylink.billers.timeout=10s` in `application.properties`, passed by `BillerConfig` into `ElectroCoAdapter`, and set on the HTTP request with `.timeout(...)`.

When it fires, the JDK client throws `HttpTimeoutException`, which is an `IOException`. The adapter catches it and returns `BillerOutcome.UNKNOWN` instead of throwing. That is deliberate: ElectroCo may have received and processed the payment, so we must not tell the customer it failed.

The same rule applies to an HTTP 500, an unreadable body or an unknown result value: all `UNKNOWN`. Only `PAID` and `REJECTED` are trusted answers.

## Q3. Which broker or event bus did you use? Which events, who receives them, why not handled straight away, and what if the receiver crashes?

The billers publish `SettlementFileReceived` when a settlement file has been parsed, and reconciliation consumes it. That is the same event whether it arrives in-process or through the broker.

The mock billers in `mocks/` let us exercise this end to end: ElectroCo, AquaCo and TopUpNet each answer their own protocol, and the settlement file is what closes the `UNKNOWN` payments afterwards.

If the settlement consumer crashes, it does not swallow the exception: the service is already idempotent per (biller, file date, file reference), so letting it fail makes the broker retry and finally park the message in the dead-letter queue. That is why a re-sent file cannot double count.

## Q4. What does the pipeline do on every push, what extra on main, how do you check health, how do you roll back?

The compose stack includes the three mock billers, so the smoke test pays a real bill through ElectroCo instead of a stub. The mocks speak the same protocols as the real integrations: signed JSON, XML, and the asynchronous callback.

That is what makes the pipeline meaningful for the billers: if an adapter breaks, the smoke test fails at the payment step, not in production.

The mocks also carry the hard cases: a biller that never answers, one that refuses, and one that sends the callback twice.

## Q5. One AI answer you had to fix: what did it suggest, what was wrong, how did you find out, what changed?

The AI wrote `TopUpNetAdapter.pay` so that any answer that was not `ACCEPTED` became `REFUSED`. That is dangerous: `REFUSED` releases the customer's hold, but TopUpNet may have received the top-up.

I wrote the failing tests first: timeout, HTTP 500, invalid JSON, no status field, and `PROCESSING`. All of them expected `UNKNOWN`, and all of them failed.

Then the AI changed `pay` so only `ACCEPTED` gives `PENDING` and `REJECTED` gives `REFUSED`, and everything doubtful is `UNKNOWN`. It was the same mistake it had already made on AquaCo and ElectroCo, which is why the rule is written in the adapter javadoc now.

---

# Abdelrahman Ashry

*Payments: state machine, idempotency, service layer, CI, compose, deploy and rollback.*

## Q1. Pick one design pattern your team used: where is it, what does it solve, what would be worse without it?

I would say State, in `com.paylink.payments`. `PaymentStates` is the enum with the eight states, and `PaymentStateMachine` holds the allowed transitions and the triggers.

It solves the risk of an illegal move on money. Every transition goes through `move(trigger)`, and a move that is not in the table throws `IllegalPaymentTransitionException`. So a payment cannot go from `FAILED` back to `COMPLETED`, and a hold cannot be captured twice.

Without it we would have had one large `switch` repeated in several services, and each new status would mean editing every place that touched a payment. The first green TDD version was actually a switch with repeated `if`s, and the AI's refactor suggested eight separate classes; we kept one enum with a body per constant because the states carry no data.

## Q2. ElectroCo does not answer within 10 seconds. What does the code do, step by step? Which states? What happens to the customer's money?

`PaymentService.send` gets `UNKNOWN` back and moves the payment with the `TIMEOUT` trigger: `SENT_TO_BILLER` becomes `UNKNOWN`. The path before that is `INITIATED` then `FUNDS_HELD`, because the wallet hold is placed before the biller is called.

`send` also has a catch-all: any runtime exception from the adapter is turned into `UNKNOWN`, so an unexpected bug cannot leave a payment stuck in `SENT_TO_BILLER`.

Only two transitions leave `UNKNOWN`: a confirmed answer gives `COMPLETED` and captures the hold, a refused answer gives `FAILED` and releases it. There is no timeout that silently refunds.

## Q3. Which broker or event bus did you use? Which events, who receives them, why not handled straight away, and what if the receiver crashes?

The switch is one property. With the broker off, the listeners run after commit on the request thread; with it on, the same listeners are `@RabbitListener` consumers.

The honest difference is the guarantee. In-process it is at-most-once and we have no outbox, so a crash between the commit and the send loses that notification. On the broker it is at-least-once, so the same message can arrive twice.

That is why the consumers are idempotent: notifications drop a redelivery by `eventId` with a unique column, the commission listener checks the `commissions` table, and reconciliation is idempotent per file.

## Q4. What does the pipeline do on every push, what extra on main, how do you check health, how do you roll back?

On main there is an extra deploy job, but it is gated: it only runs on a push to main, only on our self-hosted runner, and only when the repository variable `DEPLOY_ENABLED` is `true`.

Health is `/actuator/health` answering `"status":"UP"`. `scripts/wait-healthy.sh` polls it after a deploy with 40 tries, and the compose healthcheck uses the same endpoint.

Rollback is `scripts/deploy.sh` tagging the running image as `paylink-app:previous` before it deploys. If the health check fails it calls `scripts/rollback.sh`, which retags `previous` as `latest`, restarts only the app service with `--no-build`, and re-checks health. It does not roll back database migrations, and we say that openly.

## Q5. One AI answer you had to fix: what did it suggest, what was wrong, how did you find out, what changed?

The first green version of the idempotency guard had a race: two requests could release each other's new reservation on an expired key, so the action ran twice. I only caught it because I ran the same test 300 times and it failed 4 of them.

The AI found it while reviewing its own design, but only after I asked it to look for concurrency problems.

What changed: the store contract became one atomic reserve-or-replace-expired call, and the service no longer deletes anything. The seven tests stayed the same, which is the point: the behaviour was right, the implementation was not.

---

# Alaa Khalaf

*Accounts, wallets and fees: holds, ledger, refunds, fee strategies, the ci.yml build job.*

## Q1. Pick one design pattern your team used: where is it, what does it solve, what would be worse without it?

In the fees module we used Strategy. `FeeStrategy` is the interface, and `FixedFeeStrategy`, `PercentageFeeStrategy` and `TieredFeeStrategy` are the implementations. `FeeCalculationAdapter` picks the strategy from the fee rule.

The problem is that the fee depends on the rule type, and the rule is data, not code. With Strategy the payment flow calls one method and never knows which formula ran.

Without it we would have an `if` chain inside the payment calculation, and every new fee rule would edit the same method that moves money. Adding a rule would also mean re-running the whole payment test suite instead of one strategy test.

## Q2. ElectroCo does not answer within 10 seconds. What does the code do, step by step? Which states? What happens to the customer's money?

The customer's money stays on hold. The hold is created before the biller call, and on `UNKNOWN` nothing touches it: no capture, no release, no ledger entry.

`PaymentUnknownWithRealDelayTest` proves it with a real 12-second server and a 10-second timeout: it asserts `placeHold` was called and that `releaseHold` and `captureHold` were never called.

That is the correct behaviour for money: we do not return funds the biller may already have taken. When the outcome is finally known, `settle` either captures the hold on confirmation or releases it on refusal, and the ledger records it then.

## Q3. Which broker or event bus did you use? Which events, who receives them, why not handled straight away, and what if the receiver crashes?

The fees queue carries `payment.status.changed`, and `AgentCommissionEventListener` records the agent commission when a payment completes.

It is idempotent because a redelivery would otherwise pay the agent twice: it checks the `commissions` table for the payment before inserting, and the read takes a `FOR UPDATE` lock so two consumers cannot both pass the check.

The fee and the commission are separate from the payment transaction on purpose: the payment is already committed, and a fee problem must not roll it back.

## Q4. What does the pipeline do on every push, what extra on main, how do you check health, how do you roll back?

`ci.yml` runs `./mvnw -B clean verify`, which is tests, Checkstyle and the JaCoCo gate in one command, then uploads the Surefire and JaCoCo reports as artifacts.

After that it builds the Docker images and runs the smoke test against the compose stack.

I wrote it that way because a pipeline that only compiles proves nothing: the gate has to fail on a real defect, and the image build has to happen before the smoke test can mean anything.

## Q5. One AI answer you had to fix: what did it suggest, what was wrong, how did you find out, what changed?

For the OpenAPI docs the AI gave me a `springdoc` dependency that did not match our Spring version. The project is on Spring Boot 4.2, so springdoc has to be the 3.x line, and the AI had assumed an older pairing.

The build failed on startup, not on compile, which is why it took a moment to see.

I fixed it by adding both dependencies with the matching version. The lesson I keep: ask the AI which version it is assuming before you paste a dependency, because it answers from its training data, not from your `pom.xml`.
