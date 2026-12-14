package com.paylink.accounts.repository;

import com.paylink.accounts.domain.Hold;
import com.paylink.accounts.domain.enums.HoldStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HoldRepository extends JpaRepository<Hold, UUID> {

    List<Hold> findByWalletId(UUID walletId);

    List<Hold> findByPaymentId(UUID paymentId);

    List<Hold> findByWalletIdOrderByCreatedAtDesc(UUID walletId);

    List<Hold> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);

    Optional<Hold> findByPaymentIdAndStatus(UUID paymentId, HoldStatus status);
}
