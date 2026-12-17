# ADR-05: Reconciliation reads the settlement file, compares it, and reports

Status: Accepted
Deciders: team (Phase 2, Person 4 module)
Note: module-level ADR. If the report carries only three ADRs, this file becomes a section of the modules document.

## Context
The biller's settlement file is the record of what the biller actually did. Our own state can disagree with it: a payment left UNKNOWN after a timeout (US-13.3, US-14), or, worse, a payment we marked FAILED that the biller settled anyway (hard case 7). FR-26 asks for the comparison and a report a human can act on.

## Decision
1. The billers module publishes SettlementFileReceived(billerId, fileDate, lines); reconciliation never reads a settlement file itself and never reads the billers' tables.
2. The first write is a SettlementFile row keyed by (biller_id, file_date). A file that was already processed returns immediately, so re-running the same file produces no second report.
3. Each line is stored as a SettlementRecord and compared with the payment found through PaymentsPort.findByReference: status and amount agree means matched; amount differs is AMOUNT_MISMATCH; we have FAILED and the file says settled is SETTLED_BUT_FAILED, flagged for review; we have UNKNOWN and the line is in the file, resolved to COMPLETED; we have UNKNOWN and the line is not in the file, flagged and resolved to FAILED.
4. Payment status is changed only through PaymentsPort, never by writing the payments table.
5. The result is one ReconciliationReport with matched and mismatch counts, plus the ReconciliationDifference rows. The service runs in REQUIRES_NEW.

## Consequences
- Support reads one report per file instead of comparing two systems by hand.
- Re-running yesterday's file is safe; that is what the (biller_id, file_date) key buys.
- Payments stays the only writer of payment status, so the state machine (ADR-08) still decides what is legal.
- The key is the date, because settlement_files has no file name column. Two files for the same biller on the same date would be treated as one. Person 3 has to confirm that cannot happen.
- A settlement line whose reference PayLink does not know is skipped: the ER does not model it. That is a visible gap if a biller ever sends a stranger's line.
- The stub PaymentsPort has to be replaced by the real payments adapter before the demo, or reconciliation resolves nothing.

## Alternatives considered
- Compare in SQL with a join across payments and settlement records. Rejected: it makes reconciliation read another module's tables, which §4 forbids.
- Let reconciliation correct payments directly. Rejected: two writers of payment status, and an illegal transition becomes possible.
- Idempotency per line instead of per file. Rejected: more rows, and a re-sent file would still duplicate the report.
- Trust the file and overwrite our status. Rejected: the SETTLED_BUT_FAILED case is exactly the one a human must see.

## Traceability
FR-26, hard cases 5 and 7, US-13.3, US-14. SettlementFileReceived.java, SettlementFile.java, SettlementRecord.java, ReconciliationReport.java, ReconciliationDifference.java, DifferenceKind.java, ReconciliationService.java, ReconciliationListener.java, PaymentsPort.java, ReconciliationServiceTest.