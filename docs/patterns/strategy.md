# Pattern note: Strategy (fees)

**Owner:** Alaa (Person 1) **Module:** `fees` **Folder:** `src/main/java/com/paylink/fees/`

## 1. Problem

The service fee depends on the biller (brief section 2.6): a fixed 2.50 EGP for
electricity and water, 1.5% with a 1 EGP minimum for mobile top-up, and a tiered
fee for internet (2 EGP up to 200 EGP, 4 EGP above). A promotion can replace the
fee with 0 for one biller. A new biller must not change the code that already
works (hard case 8), and rule values must be editable without redeploying (FR-24).

## 2. Solution

`FeeStrategy` has one method, `BigDecimal calculate(BigDecimal paymentAmount)`.
One class per fee type implements it:

| Class                   | Rule                                                        |
| ----------------------- | ----------------------------------------------------------- |
| `FixedFeeStrategy`      | the configured fixed amount                                 |
| `PercentageFeeStrategy` | `amount * percentage / 100`, never below the minimum fee    |
| `TieredFeeStrategy`     | `below` up to and including the threshold, `above` after it |

`FeeCalculationAdapter` (implements `payments.FeePort`) reads the biller's active
row of `fee_rules`, builds the matching strategy and asks it for the fee. An active
row of `promotions` for the biller replaces the strategy result. All values come
from the `fee_rules` and `promotions` tables, seeded by `V5` and edited through
`FeeConfigurationController`.

## 3. Folder map

| Pattern part        | File                                                                                 |
| ------------------- | ------------------------------------------------------------------------------------ |
| Strategy interface  | `fees/FeeStrategy.java`                                                              |
| Concrete strategies | `fees/FixedFeeStrategy.java`, `PercentageFeeStrategy.java`, `TieredFeeStrategy.java` |
| Context             | `fees/FeeCalculationAdapter.java`                                                    |
| Admin editing       | `fees/FeeConfigurationService.java`, `fees/web/FeeConfigurationController.java`      |

## 4. Tests

`FeeStrategiesTest`, `FeeCalculationAdapterTest`, `FeePromotionIntegrationTest`.

## 5. Still to write by the student (graded, cannot be generated)

The brief asks for the code before, the AI refactoring prompt and answer, and your
critique of that answer. Copy the real prompt and answer from `docs/prompt-log.md`
and write what was wrong, unnecessary or risky in the AI answer.
