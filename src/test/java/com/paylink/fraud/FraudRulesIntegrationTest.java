package com.paylink.fraud;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Integration coverage for the persisted single, daily and velocity fraud
 * limits.
 */
@SpringBootTest(properties = "paylink.payments.enabled=false")
class FraudRulesIntegrationTest {
        @Autowired
        private AccountApplicationService accounts;
        @Autowired
        private SinglePaymentLimitRule singlePayment;
        @Autowired
        private DailyPaymentLimitRule dailyPayment;
        @Autowired
        private VelocityRule velocity;
        @Autowired
        private BlockedAccountRule blockedAccount;
        @Autowired
        private JdbcTemplate jdbc;
        @Autowired
        private Clock clock;

        @Test
        void enforcesMinimumAndMaximumSinglePayment() {
                UUID accountId = customer().getId();

                assertThat(singlePayment.check(accountId, Money.of("4.99")))
                                .contains("Minimum payment is 5.00 EGP");
                assertThat(singlePayment.check(accountId, Money.of("10000.01")))
                                .contains("Maximum single payment is 10000.00 EGP");
                assertThat(singlePayment.check(accountId, Money.of("10000.00"))).isEmpty();
        }

        @Test
        void appliesTheBasicDailyLimitToExistingSuccessfulPayments() {
                UUID accountId = customer().getId();
                insertPayment(accountId, new BigDecimal("4999.00"), "COMPLETED");
                insertPayment(accountId, new BigDecimal("1.00"), "INITIATED");

                assertThat(dailyPayment.check(accountId, Money.of("1.00"))).isEmpty();

                insertPayment(accountId, new BigDecimal("1.00"), "INITIATED");

                assertThat(dailyPayment.check(accountId, Money.of("1.00")))
                                .contains("Daily basic limit of 5000.00 EGP exceeded");
        }

        @Test
        void blocksAfterMoreThanFivePaymentsWithinSixtySecondsForTenMinutes() {
                UUID accountId = customer().getId();
                for (int index = 0; index < 6; index++) {
                        insertPayment(accountId, new BigDecimal("10.00"), "INITIATED");
                }

                assertThat(velocity.check(accountId, Money.of("10.00")))
                                .hasValueSatisfying(reason -> assertThat(reason)
                                                .startsWith("More than 5 payments within 60 seconds")
                                                .contains("blocked for 10 minutes"));
                assertThat(blockedAccount.check(accountId, Money.of("10.00")))
                                .contains("Account is blocked");
                Integer remainingMinutes = jdbc.queryForObject(
                                "SELECT DATEDIFF('MINUTE', ?, blocked_until) "
                                                + "FROM accounts WHERE id = ?",
                                Integer.class, java.time.LocalDateTime.now(clock), accountId);
                assertThat(remainingMinutes).isBetween(9, 10);
        }

        private Account customer() {
                String unique = UUID.randomUUID().toString();
                return accounts.register("Fraud Test", "+207" + unique.replace("-", "").substring(0, 9),
                                "fraud-" + unique + "@paylink.test", "password123".toCharArray(),
                                Role.CUSTOMER, null);
        }

        private void insertPayment(UUID accountId, BigDecimal amount, String status) {
                UUID paymentId = UUID.randomUUID();
                UUID walletId = jdbc.queryForObject("SELECT id FROM wallets WHERE account_id = ?",
                                UUID.class, accountId);
                jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, "
                                + "biller_service_id, biller_account_ref, idempotency_key, amount, "
                                + "fee_amount, total_amount, status) VALUES (?, ?, ?, ?, "
                                + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), "
                                + "?, ?, ?, 0.00, ?, ?)",
                                paymentId, "FRAUD-" + paymentId, accountId, walletId,
                                "meter-" + paymentId, "fraud-idem-" + paymentId, amount, amount, status);
        }
}
