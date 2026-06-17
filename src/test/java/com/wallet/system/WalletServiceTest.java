package com.wallet.system;

import com.wallet.system.dto.CreateUserRequest;
import com.wallet.system.dto.CreateUserResponse;
import com.wallet.system.dto.TransferRequest;
import com.wallet.system.dto.TransferResponse;
import com.wallet.system.exception.AccountNotFoundException;
import com.wallet.system.exception.InsufficientBalanceException;
import com.wallet.system.model.Account;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.UserService;
import com.wallet.system.service.WalletService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WalletServiceTest {

    @Autowired
    private UserService userService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private AccountRepo accountRepo;

    @Autowired
    private WalletBalanceRepo walletBalanceRepo;

    @Autowired
    private UserRepo userRepo;

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createUser_shouldCreateUserAccountAndWallet() throws Exception {
        CreateUserRequest request = new CreateUserRequest();
        request.setEmail("test@example.com");
        request.setPhoneNumber("08010000000");
        request.setFirstName("Test");
        request.setPassword("password123");

        CreateUserResponse response = userService.createUser(request);

        assertNotNull(response.getUserId());
        assertEquals("test@example.com", response.getEmail());

        Account account = waitForAccount(response.getUserId());
        assertNotNull(account);

        WalletBalance wallet = walletBalanceRepo.findByAccount(account).orElseThrow();
        assertEquals(new BigDecimal("0.00"), wallet.getAmount());
    }

    @Test
    void transferFunds_shouldTransferBalanceBetweenAccounts() throws Exception {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("alice@example.com");
        req1.setPhoneNumber("08010000001");
        req1.setFirstName("Alice");
        req1.setPassword("password123");
        CreateUserResponse alice = userService.createUser(req1);

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("bob@example.com");
        req2.setPhoneNumber("08010000002");
        req2.setFirstName("Bob");
        req2.setPassword("password123");
        CreateUserResponse bob = userService.createUser(req2);

        Account aliceAccount = waitForAccount(alice.getUserId());
        Account bobAccount = waitForAccount(bob.getUserId());

        fundAccount(aliceAccount.getAccountNumber(), BigDecimal.valueOf(500));

        authenticateAs("alice@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(bobAccount.getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        TransferResponse result = walletService.transferFunds(transfer);

        assertEquals(new BigDecimal("400.00"), result.getFromBalance());
        assertEquals(new BigDecimal("100.00"), result.getToBalance());
    }

    @Test
    void transferFunds_shouldFailWhenInsufficientBalance() throws Exception {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("alice2@example.com");
        req1.setPhoneNumber("08010000003");
        req1.setFirstName("Alice");
        req1.setPassword("password123");

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("bob2@example.com");
        req2.setPhoneNumber("08010000004");
        req2.setFirstName("Bob");
        req2.setPassword("password123");
        CreateUserResponse bob = userService.createUser(req2);

        Account bobAccount = waitForAccount(bob.getUserId());

        authenticateAs("alice2@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(bobAccount.getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(InsufficientBalanceException.class, () -> {
            walletService.transferFunds(transfer);
        });
    }

    @Test
    void transferFunds_shouldFailForNonExistentAccount() throws Exception {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("alice3@example.com");
        req1.setPhoneNumber("08010000007");
        req1.setFirstName("Alice");
        req1.setPassword("password123");
        CreateUserResponse alice = userService.createUser(req1);

        waitForAccount(alice.getUserId());
        authenticateAs("alice3@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(9999999999L);
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(AccountNotFoundException.class, () -> {
            walletService.transferFunds(transfer);
        });
    }

    @Test
    void transferFunds_shouldFailForNegativeAmount() throws Exception {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("charlie@example.com");
        req1.setPhoneNumber("08010000005");
        req1.setFirstName("Charlie");
        req1.setPassword("password123");

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("dave@example.com");
        req2.setPhoneNumber("08010000006");
        req2.setFirstName("Dave");
        req2.setPassword("password123");
        CreateUserResponse c2 = userService.createUser(req2);

        Account c2Account = waitForAccount(c2.getUserId());

        authenticateAs("charlie@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(c2Account.getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(-50));

        assertThrows(IllegalArgumentException.class, () -> {
            walletService.transferFunds(transfer);
        });
    }

    private void fundAccount(Long accountNumber, BigDecimal amount) {
        Account account = accountRepo.findByAccountNumber(accountNumber).orElseThrow();
        WalletBalance wallet = walletBalanceRepo.findByAccount(account).orElseThrow();
        wallet.credit(amount);
        walletBalanceRepo.save(wallet);
    }

    private void authenticateAs(String email) {
        UserDetails userDetails = new User(email, "", Collections.emptyList());
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Account waitForAccount(Long userId) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            var opt = accountRepo.findByUserEmail(
                    userRepo.findById(userId).orElseThrow().getEmail());
            if (opt.isPresent()) {
                return opt.get();
            }
            Thread.sleep(100);
        }
        throw new RuntimeException("Account not created for user " + userId + " within timeout");
    }
}
