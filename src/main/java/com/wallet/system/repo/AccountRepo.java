package com.wallet.system.repo;

import com.wallet.system.model.Account;
import com.wallet.system.model.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepo extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(Long accountNumber);

    Optional<Account> findByUserEmail(String email);

    boolean existsByAccountNumber(Long accountNumber);

    @Query("SELECT a FROM Account a JOIN FETCH a.user WHERE a.user.status = :status")
    List<Account> findByUserStatus(@Param("status") UserStatus status);
}
