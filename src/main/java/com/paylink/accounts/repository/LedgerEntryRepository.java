package com.paylink.accounts.repository;

import com.paylink.accounts.domain.LedgerEntry;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Insert/read-only repository: ledger entries must never be updated or deleted. */
public interface LedgerEntryRepository extends Repository<LedgerEntry, UUID> {

    LedgerEntry save(LedgerEntry ledgerEntry);

    Optional<LedgerEntry> findById(UUID id);

    @Query("SELECT COALESCE(SUM(entry.availableDelta), 0) "
            + "FROM LedgerEntry entry WHERE entry.walletId = :walletId")
    BigDecimal sumAvailableDeltaByWalletId(@Param("walletId") UUID walletId);

    @Query("SELECT COALESCE(SUM(entry.heldDelta), 0) "
            + "FROM LedgerEntry entry WHERE entry.walletId = :walletId")
    BigDecimal sumHeldDeltaByWalletId(@Param("walletId") UUID walletId);

    List<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(UUID walletId);

    List<LedgerEntry> findByPaymentId(UUID paymentId);

    List<LedgerEntry> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);
}
