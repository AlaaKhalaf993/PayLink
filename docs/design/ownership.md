# Ownership

Each module has exactly one owner. The owner answers for its code, its tests and its row in the report.

| Module | Package | Owner | Tables it owns | Publishes | Consumes | Status (18 Dec) |
|---|---|---|---|---|---|---|
| accounts | com.paylink.accounts | Alaa | accounts, wallets, ledger_entries, holds, top_ups | none | none | done |
| catalog | com.paylink.catalog | Shaza | billers, biller_services, biller_required_fields | none | none | done |
| payments | com.paylink.payments | Abdelrahman | payments, payment_status_history, idempotency_records, refund_requests | PaymentEvent | BillerOutcome | done |
| billers | com.paylink.billers | Shaza | biller_callbacks, requery_attempts | SettlementFileReceived | none | adapters done; settlement parsing and the 1/5/15 re-query not started |
| fees | com.paylink.fees | Alaa | fee_rules, promotions, commissions | none | none | done |
| fraud | com.paylink.fraud | Alaa | limit_rules, fraud_configuration | none | none | done |
| notifications | com.paylink.notifications | Mariam Mohamed Ali | notifications | none | PaymentEvent | done |
| reconciliation | com.paylink.reconciliation | Mariam Mohamed Ali | settlement_files, settlement_records, reconciliation_reports, reconciliation_differences | none | SettlementFileReceived | done |
| audit (cross-cutting) | com.paylink.audit | Alaa | audit_logs | none | none | the code sits in shared today, not moved to com.paylink.audit |

Rules: a module reads and writes only its own tables; other modules talk to it through its public interface or an event. Nine files break the first rule today and they are listed in architecture.md section 4.4, so the report should not claim the rule holds without that caveat.