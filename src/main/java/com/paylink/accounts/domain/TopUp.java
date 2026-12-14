package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.TopUpStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** A wallet funding request. A successful top-up is booked through a ledger entry. */
@Entity
@Table(name = "top_ups")
public class TopUp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;

    @Enumerated(EnumType.STRING)
    @Column(name = "funding_source", nullable = false, length = 30, updatable = false)
    private FundingSource fundingSource;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2,
            updatable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TopUpStatus status = TopUpStatus.PENDING;

    @Column(name = "ledger_entry_id")
    private UUID ledgerEntryId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected TopUp() {
    }

    public TopUp(UUID walletId, FundingSource fundingSource, BigDecimal amount) {
        this.walletId = walletId;
        this.fundingSource = fundingSource;
        this.amount = amount;
        this.status = TopUpStatus.PENDING;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = TopUpStatus.PENDING;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public FundingSource getFundingSource() {
        return fundingSource;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TopUpStatus getStatus() {
        return status;
    }

    public void setStatus(TopUpStatus status) {
        this.status = status;
    }

    public UUID getLedgerEntryId() {
        return ledgerEntryId;
    }

    public void setLedgerEntryId(UUID ledgerEntryId) {
        this.ledgerEntryId = ledgerEntryId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
