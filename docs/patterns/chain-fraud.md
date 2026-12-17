# Chain of Responsibility — fraud checks

Where: `com.paylink.fraud` (`FraudRule`, `FraudChain`, `BlockedAccountRule`,
`SinglePaymentLimitRule`, `DailyPaymentLimitRule`, `VelocityRule`).
Owner: Person 1. The payments module only sees the `FraudPort` interface.

## The problem

Before money is held, four different checks have to pass, and they are not the same kind of
check:

1. the account is not blocked (and not blocked until some future time),
2. the single payment is between the configured minimum and maximum,
3. the day's total for this account stays under the daily limit for its verification level,
4. the account is not paying faster than the velocity rule allows (5 payments in 60 seconds
   blocks it for 10 minutes).

They run in order, the first refusal wins, and each one answers with the sentence the customer
sees. The order matters: an account that is blocked should be told it is blocked, not told its
amount is too small.

## Code before

The honest "before" is a single method that checks everything in sequence:

```java
if (isBlocked(accountId)) return Optional.of("Account is blocked");
if (amount < minimum || amount > maximum) return Optional.of("Amount is outside the limits");
if (spentToday.add(amount) > dailyLimit) return Optional.of("Daily limit exceeded");
if (paymentsInLastMinute >= 5) return Optional.of("Too many payments, account blocked");
return Optional.empty();
```

Every new rule edits this method, and the method ends up holding four unrelated queries, four
unrelated failure messages and a growing set of branches that are impossible to test one at a
time.

## What was produced, and the critique

The fraud module was written by Person 1 with AI assistance; its prompts are in
`docs/prompt-log.md`. Two real critiques from the payments side:

The first is duplication again. While the fraud module was landing, the payments module still
carried `ChainFraudPort` behind `@ConditionalOnMissingBean(FraudPort.class)`, with its own two
rules. That meant two implementations of the same policy, and a reviewer reading a payment
failure message could not tell which one produced it.

The second is about the order. `FraudChain` takes `List<FraudRule>` and copies it with
`List.copyOf`. Spring injects that list in `@Order` order, so the rule order is declared on the
rules (`@Order(1)`, `@Order(2)`, `@Order(3)`) and not in the chain. That is the right split: the
chain does not know the rules, and a new rule arrives with its own position.

## Final code

```java
public interface FraudRule {
    Optional<String> check(UUID accountId, Money amount);
}

@Component
public class FraudChain implements FraudPort {
    private final List<FraudRule> rules;

    public FraudChain(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public Optional<String> rejectionReason(UUID accountId, Money amount) {
        for (FraudRule rule : rules) {
            Optional<String> reason = rule.check(accountId, amount);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }
}
```

A rule is one class with one query:

```java
@Component
@Order(1)
public class BlockedAccountRule implements FraudRule {
    @Override
    public Optional<String> check(UUID accountId, Money amount) {
        Integer blocked = jdbc.queryForObject(
                "SELECT COUNT(*) FROM accounts WHERE id = ? AND is_blocked = TRUE "
                        + "AND (blocked_until IS NULL OR blocked_until > CURRENT_TIMESTAMP)",
                Integer.class, accountId);
        return blocked != null && blocked > 0
                ? Optional.of("Account is blocked") : Optional.empty();
    }
}
```

## Why this is Chain of Responsibility

The request (one payment) travels along a chain of handlers that share one interface. Each
handler decides alone whether it can refuse; a handler that says nothing passes the request on.
The sender (`PaymentService`) only knows the head of the chain, never the rules.

## What it costs

The chain stops at the first refusal, so the customer sees one reason, not all of them. That is
what the brief asks for, but it means a customer with two problems fixes one and comes back.
The rule order is now a real design decision that lives in annotations, and it is easy to get
wrong without noticing: nothing fails if two rules share an `@Order`.
