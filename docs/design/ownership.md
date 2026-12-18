# Ownership

Each module has exactly one owner. The owner answers for its code, its tests and its row in the report.

| Module                | Package                                | Owner              | Tables it owns                                                                           | Publishes              | Consumes                  | Status (12 Dec)                                   |
| --------------------- | -------------------------------------- | ------------------ | ---------------------------------------------------------------------------------------- | ---------------------- | ------------------------- | ------------------------------------------------- |
| accounts              | com.paylink.accounts                   | Alaa               | accounts, wallets, ledger_entries, holds, top_ups                                        | none                   | none                      | implemented (hexagonal); tests not yet run on CI  |
| catalog               | com.paylink.catalog                    | Shaza              | billers, biller_services, biller_required_fields                                         | none                   | none                      | done                                              |
| payments              | com.paylink.payments                   | Abdelrahman        | payments, payment_status_history, idempotency_records, refund_requests                   | PaymentEvent           | BillerResult              | state machine done, orchestration not started     |
| billers               | com.paylink.billers                    | Shaza              | biller_callbacks, requery_attempts                                                       | SettlementFileReceived | none                      | adapters and settlement parsing not started       |
| fees                  | com.paylink.fees                       | Alaa               | fee_rules, promotions, commissions                                                       | none                   | PaymentEvent (commission) | implemented; agent attribution waits for payments |
| fraud                 | com.paylink.fraud                      | Alaa               | limit_rules, fraud_configuration                                                         | none                   | none                      | implemented                                       |
| notifications         | com.paylink.notifications              | Mariam Mohamed Ali | notifications                                                                            | none                   | PaymentEvent              | done (this week)                                  |
| reconciliation        | com.paylink.reconciliation             | Mariam Mohamed Ali | settlement_files, settlement_records, reconciliation_reports, reconciliation_differences | none                   | SettlementFileReceived    | not started                                       |
| audit (cross-cutting) | com.paylink.shared (`AuditLogService`) | Alaa               | audit_logs                                                                               | none                   | none                      | implemented                                       |

Rules: a module reads and writes only its own tables; other modules talk to it through its public interface or an event. Nine files break the first rule today and they are listed in architecture.md section 4.4, so the report should not claim the rule holds without that caveat.

Documented exceptions to the rule above (read-only SQL, no writes to another module's table):

- `accounts` reads `payments.fee_amount` and `payments.customer_account_id` when a hold is captured, because `WalletPort.captureHold(paymentId)` carries no fee.
- `fees` reads `billers`, `biller_services` (service code to biller) and, for commission, `payments.agent_account_id`.
- `fraud` reads `payments` (daily total and velocity count) and `accounts` (verification level, block status).

