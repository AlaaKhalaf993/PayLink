package com.paylink.reconciliation;

import com.paylink.shared.SettlementFileReceived;
import com.paylink.shared.SettlementFileReceived.SettlementLine;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compares one settlement file with our payments and writes the report (FR-26).
 * Idempotent per (biller, file date, file reference): a file that was already
 * reconciled is not processed twice.
 */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final SettlementFileRepository files;
    private final SettlementRecordRepository records;
    private final ReconciliationReportRepository reports;
    private final ReconciliationDifferenceRepository differences;
    private final PaymentsPort payments;

    public ReconciliationService(SettlementFileRepository files, SettlementRecordRepository records,
                                 ReconciliationReportRepository reports,
                                 ReconciliationDifferenceRepository differences,
                                 PaymentsPort payments) {
        this.files = files;
        this.records = records;
        this.reports = reports;
        this.differences = differences;
        this.payments = payments;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ReconciliationReport reconcile(SettlementFileReceived event) {
        Optional<SettlementFile> alreadyDone = files.findByBillerIdAndFileDateAndBillerFileRef(
                event.billerId(), event.fileDate(), event.fileRef());
        if (alreadyDone.isPresent()) {
            log.info("Settlement file {} for biller {} on {} was already reconciled",
                    event.fileRef(), event.billerId(), event.fileDate());
            return reports.findBySettlementFileId(alreadyDone.get().id()).orElseThrow();
        }
        return runReconciliation(event);
    }

    private ReconciliationReport runReconciliation(SettlementFileReceived event) {
        SettlementFile file = files.save(
                new SettlementFile(event.billerId(), event.fileDate(), event.fileRef()));
        ReconciliationReport report = reports.save(new ReconciliationReport(file.id()));

        int matched = 0;
        List<ReconciliationDifference> found = new ArrayList<>();
        Set<UUID> paymentsSeenInFile = new HashSet<>();

        for (SettlementLine line : event.lines()) {
            SettlementRecord record = records.save(new SettlementRecord(file.id(),
                    line.billerReference(), line.amount(), line.billerStatus()));

            Optional<PaymentView> maybePayment = payments.findByReference(line.billerReference());
            if (maybePayment.isEmpty()) {
                found.add(ReconciliationDifference.of(report.id(), record.id(), null,
                        DifferenceKind.UNKNOWN_REFERENCE));
                continue;
            }
            PaymentView payment = maybePayment.get();
            paymentsSeenInFile.add(payment.paymentId());
            record.linkToPayment(payment.paymentId());
            records.save(record);

            if ("UNKNOWN".equals(payment.status())) {
                payments.resolveUnknown(payment.paymentId(), true);
                matched++;
            } else if ("FAILED".equals(payment.status())) {
                found.add(ReconciliationDifference.of(report.id(), record.id(), payment.paymentId(),
                        DifferenceKind.SETTLED_BUT_FAILED));
            } else if (payment.amount().compareTo(line.amount()) != 0) {
                found.add(ReconciliationDifference.of(report.id(), record.id(), payment.paymentId(),
                        DifferenceKind.AMOUNT_MISMATCH));
            } else {
                matched++;
            }
        }

        for (PaymentView unknown : payments.unknownPayments()) {
            if (!paymentsSeenInFile.contains(unknown.paymentId())) {
                found.add(ReconciliationDifference.of(report.id(), null, unknown.paymentId(),
                        DifferenceKind.UNKNOWN_NOT_IN_FILE));
                payments.resolveUnknown(unknown.paymentId(), false);
            }
        }

        differences.saveAll(found);
        report.recordCounts(matched, found.size());
        return reports.save(report);
    }
}