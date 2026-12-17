# Strategy — fee calculation

Where: `com.paylink.fees` (`FeeStrategy`, `FixedFeeStrategy`, `PercentageFeeStrategy`,
`TieredFeeStrategy`, `FeeCalculationAdapter`).
Owner: Person 1 (wallet and product). The payments module only sees the `FeePort` interface.

## The problem

A service fee is not one formula. The brief needs at least three shapes at once:

- a fixed fee per bill (ElectroCo and AquaCo: 2.50 EGP),
- a percentage with a floor (TopUpNet: 1.5% with a 1.00 EGP minimum),
- a two-tier fee around a threshold (NetCo: 2.00 up to 200.00, 4.00 above it).

The fee rule lives in the database (`fee_rules`), so the shape is data, not a compile-time
decision. Adding a fourth shape must not touch the payment flow.

## Code before

The first working version had the shape decided by a switch inside one method:

```java
BigDecimal fee;
switch (type) {
  case "FIXED" -> fee = fixed;
  case "PERCENTAGE" -> fee = amount.multiply(percentage).divide(HUNDRED, 2, HALF_UP)
      .max(minFee);
  case "TIERED" -> fee = amount.compareTo(threshold) <= 0 ? below : above;
  default -> fee = BigDecimal.ZERO;
}
return fee.setScale(2, RoundingMode.HALF_UP);
```

It passes the tests, and that is exactly the trap. Every new shape edits the same method, the
rounding rule is applied once at the end for all shapes, and a shape that needs its own rounding
or its own validation has nowhere to put it. The method also cannot be tested shape by shape
without rebuilding the whole rule record.

## What was produced, and the critique

The fee module was written by Person 1 with AI assistance; the prompts for that module are in
`docs/prompt-log.md`. What I can show as a real critique is from the payments side, tonight.

The payments module still carried its own fee implementation (`JdbcFeePort`) behind
`@ConditionalOnMissingBean(FeePort.class)`. It computed the same three shapes, but it did not
read `promotions`, so a promotion would have been silently ignored, and it ordered rules
differently. That is the classic outcome of a duplicated decision: two places that both claim
to know the fee. We deleted `JdbcFeePort` and the bean, so `FeeCalculationAdapter` is the only
implementation of `FeePort` in the application.

The second critique is smaller and stays in the final code: the strategies do their own rounding
(`HALF_UP` for the percentage, `UNNECESSARY` for the fixed and tiered fees). `UNNECESSARY` is
deliberate. A fixed fee of 2.505 is a configuration bug, and it should fail loudly instead of
being rounded into something nobody chose.

## Final code

```java
public interface FeeStrategy {
    BigDecimal calculate(BigDecimal paymentAmount);
}

public class PercentageFeeStrategy implements FeeStrategy {
    private final BigDecimal percentage;
    private final BigDecimal minimumFee;

    @Override
    public BigDecimal calculate(BigDecimal paymentAmount) {
        if (paymentAmount == null || paymentAmount.signum() < 0) {
            throw new IllegalArgumentException("paymentAmount must be non-negative");
        }
        BigDecimal percentageFee = paymentAmount.multiply(percentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return percentageFee.max(minimumFee).setScale(2, RoundingMode.HALF_UP);
    }
}
```

The adapter picks the strategy from the rule row and applies it:

```java
private FeeRule rule = rules.isEmpty() ? defaultRule(context.category()) : rules.get(0);
return new Money(strategy(rule).calculate(amount.amount()));
```

## Why this is Strategy

The context (`FeeCalculationAdapter`) holds a reference to the `FeeStrategy` interface and does
not know which shape it got. Each shape is a class with its own constructor validation and its
own rounding rule, and adding a shape means adding one class plus one line in the factory
method, with no edit to the adapter, the payment service, or any existing test.

## What it costs

One class per shape, and the mapping from a database row to a strategy has to stay honest: if a
rule row has a `fee_type` nobody handles, the factory must reject it rather than fall back to
zero. The current code falls back to the category default when there is no rule at all, which is
the documented behaviour, but it must not be confused with "unknown type".
