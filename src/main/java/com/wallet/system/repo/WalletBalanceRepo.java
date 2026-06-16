package com.wallet.system.repo;

import com.wallet.system.model.Account;
import com.wallet.system.model.WalletBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WalletBalanceRepo extends JpaRepository<WalletBalance, Long> {
    Optional<WalletBalance> findByAccount(Account account);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WalletBalance> findByAccountId(Long accountId);
}
