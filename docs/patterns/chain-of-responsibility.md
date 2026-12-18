# Pattern note: Chain of Responsibility (fraud checks)

**Owner:** Alaa (Person 1) **Module:** `fraud` **Folder:** `src/main/java/com/paylink/fraud/`

## 1. Problem

Before money is held, a payment must pass several independent checks (brief 2.2
step 4): the account is not blocked, the amount is inside the single-payment
bounds, the daily limit of the verification level is not exceeded, and the account
is not paying too fast. The first failing check must stop the payment with a clear
reason (FR-18, FR-19), and a new check must be addable without editing the others.

## 2. Solution

`FraudRule` has one method, `Optional<String> check(UUID accountId, Money amount)`:
empty means "pass", a value is the rejection reason. `FraudChain` (implements
`payments.FraudPort`) receives the rules as an ordered list and stops at the first
rule that refuses. Spring injects the rules sorted by `@Order`:

| Order | Rule                     | Reads                                                        |
| ----- | ------------------------ | ------------------------------------------------------------ |
| 1     | `BlockedAccountRule`     | `accounts.is_blocked`, `blocked_until`                       |
| 2     | `SinglePaymentLimitRule` | `fraud_configuration`                                        |
| 3     | `DailyPaymentLimitRule`  | `limit_rules`, `payments`, `accounts.verification_level`     |
| 4     | `VelocityRule`           | `limit_rules`, `payments`; blocks the account for 10 minutes |

The limits are database values (`limit_rules`), so an admin edits them through
`PUT /api/v1/admin/fraud/limits` without redeploying (FR-24).

Note for the report: the chain is a loop over an ordered list, not rules that hold
a reference to the next rule. The behaviour is the same (each link decides, the
first refusal ends the chain), and the list form keeps every rule free of the
others.

## 3. Folder map

| Pattern part        | File                                                                                    |
| ------------------- | --------------------------------------------------------------------------------------- |
| Handler interface   | `fraud/FraudRule.java`                                                                  |
| Concrete handlers   | `BlockedAccountRule`, `SinglePaymentLimitRule`, `DailyPaymentLimitRule`, `VelocityRule` |
| Chain / client port | `fraud/FraudChain.java`                                                                 |

## 4. Tests

`FraudChainTest` (stops at first refusal, passes when all pass) and
`FraudRulesIntegrationTest` (bounds, daily limit, velocity block).

## 5. Still to write by the student (graded, cannot be generated)

Code before, the real AI prompt and answer from `docs/prompt-log.md`, and your
critique of the answer.
