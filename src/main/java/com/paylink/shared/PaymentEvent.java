package com.paylink.shared;
import java.time.Instant;
import java.util.UUID;

/**
 * Published by payments after the transaction commits, consumed by notifications
 * (and later by reconciliation). It lives in shared so no module imports another module.
 */
public record PaymentEvent(
        UUID paymentId,
        UUID accountId,
        Reference reference,
        Money amount,
        String newStatus,
        String failureReason,
        Instant occurredAt) {

    public PaymentEvent {
        require(paymentId != null, "paymentId");
        require(accountId != null, "accountId");
        require(reference != null, "reference");
        require(amount != null, "amount");
        require(newStatus != null && !newStatus.isBlank(), "newStatus");
        if (occurredAt == null) {
            occurredAt = Instant.now();
        }
    }

    /** True when the customer must be told why (FR-22, glossary failureReason). */
    public boolean isFailure() {
        return "FAILED".equals(newStatus) || "REJECTED".equals(newStatus);
    }

    private static void require(boolean condition, String name) {
        if (!condition) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}