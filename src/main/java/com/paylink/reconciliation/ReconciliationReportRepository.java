package com.paylink.reconciliation;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationReportRepository extends JpaRepository<ReconciliationReport, UUID> {

Optional<ReconciliationReport> findBySettlementFileId(UUID settlementFileId);
}