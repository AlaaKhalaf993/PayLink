# Ownership

Each module has exactly one owner. The owner answers for its code, its tests and its row in the report.

| Module | Package | Owner | Tables it owns | Publishes | Consumes | Status (12 Dec) |
|---|---|---|---|---|---|---|
| accounts | com.paylink.accounts | Alaa | accounts, wallets, ledger_entries, holds, top_ups | none | none | not started |
| catalog | com.paylink.catalog | Shaza | billers, biller_services, biller_required_fields | none | none | done |
| payments | com.paylink.payments | Abdelrahman | payments, payment_status_history, idempotency_records, refund_requests | PaymentEvent | BillerResult | state machine done, orchestration not started |
| billers | com.paylink.billers | Shaza | biller_callbacks, requery_attempts | SettlementFileReceived | none | adapters and settlement parsing not started |
| fees | com.paylink.fees | Alaa | fee_rules, promotions, commissions | none | none | not started |
| fraud | com.paylink.fraud | Alaa | limit_rules | none | none | not started |
| notifications | com.paylink.notifications | Mariam Mohamed Ali | notifications | none | PaymentEvent | done (this week) |
| reconciliation | com.paylink.reconciliation | Mariam Mohamed Ali | settlement_files, settlement_records, reconciliation_reports, reconciliation_differences | none | SettlementFileReceived | not started |
| audit (cross-cutting) | com.paylink.audit | Alaa | audit_logs | none | none | not started |

Rules: a module reads and writes only its own tables; other modules talk to it through its public interface or an event.