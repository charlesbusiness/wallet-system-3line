package com.wallet.system.service;

import com.wallet.system.model.Account;
import com.wallet.system.model.User;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.email.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountProvisioningService {

    private final UserRepo userRepo;
    private final AccountRepo accountRepo;
    private final WalletBalanceRepo walletBalanceRepo;
    private final AccountNumberGenerator accountNumberGenerator;
    private final EmailService emailService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Account provision(Long userId, String email, String rawPassword) {
        Long accountNumber = accountNumberGenerator.generate();
        User user = userRepo.getReferenceById(userId);
        Account account = new Account(accountNumber, user);
        account = accountRepo.save(account);

        WalletBalance walletBalance = new WalletBalance(account);
        walletBalanceRepo.save(walletBalance);

        user.activate();
        userRepo.save(user);

        emailService.sendAccountCreated(email, accountNumber, rawPassword);
        return account;
    }
}
