package com.paylink.accounts.repository;

import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.enums.TopUpStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopUpRepository extends JpaRepository<TopUp, UUID> {

    List<TopUp> findByWalletIdOrderByCreatedAtDesc(UUID walletId);

    List<TopUp> findByStatus(TopUpStatus status);
}
