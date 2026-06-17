package com.wallet.system.repo;

import com.wallet.system.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountRepo extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(Long accountNumber);

    Optional<Account> findByUserEmail(String email);

    boolean existsByAccountNumber(Long accountNumber);
}
