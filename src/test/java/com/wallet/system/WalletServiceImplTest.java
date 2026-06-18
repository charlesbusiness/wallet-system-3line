package com.wallet.system;

import com.wallet.system.dto.request.CreateUserRequest;
import com.wallet.system.dto.response.CreateUserResponse;
import com.wallet.system.dto.request.FundingRequest;
import com.wallet.system.dto.response.FundingResponse;
import com.wallet.system.dto.request.TransferRequest;
import com.wallet.system.dto.response.TransferResponse;
import com.wallet.system.exception.AccountNotFoundException;
import com.wallet.system.exception.InsufficientBalanceException;
import com.wallet.system.model.Account;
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
import java.util.Optional;

import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WalletServiceImplTest {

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
    void transferFunds_shouldTransferBalanceBetweenAccounts() {
        CreateUserResponse alice = createUser("alice@example.com", "08010000001", "Alice");
        CreateUserResponse bob = createUser("bob@example.com", "08010000002", "Bob");

        Account aliceAccount = waitForAccount(alice.getUserId());

        authenticateAs("alice@example.com");

        FundingRequest funding = new FundingRequest();
        funding.setAmount(BigDecimal.valueOf(500));
        walletService.fundAccount(funding);

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(waitForAccount(bob.getUserId()).getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        TransferResponse result = walletService.transferFunds(transfer);

        assertEquals(new BigDecimal("400.00"), result.getFromBalance());
        assertEquals(new BigDecimal("100.00"), result.getToBalance());
    }

    @Test
    void transferFunds_shouldFailWhenInsufficientBalance() {
        CreateUserResponse alice = createUser("alice2@example.com", "08010000003", "Alice");
        createUser("bob2@example.com", "08010000004", "Bob");

        waitForAccount(alice.getUserId());
        authenticateAs("alice2@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(waitForAccount(getUserId("bob2@example.com")).getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(InsufficientBalanceException.class, () ->
                walletService.transferFunds(transfer));
    }

    @Test
    void transferFunds_shouldFailForNonExistentAccount() {
        CreateUserResponse alice = createUser("alice3@example.com", "08010000007", "Alice");

        waitForAccount(alice.getUserId());
        authenticateAs("alice3@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(9999999999L);
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(AccountNotFoundException.class, () ->
                walletService.transferFunds(transfer));
    }

    @Test
    void transferFunds_shouldFailForNegativeAmount() {
        CreateUserResponse charlie = createUser("charlie@example.com", "08010000005", "Charlie");
        CreateUserResponse dave = createUser("dave@example.com", "08010000006", "Dave");

        waitForAccount(charlie.getUserId());
        authenticateAs("charlie@example.com");

        TransferRequest transfer = new TransferRequest();
        transfer.setToAccount(waitForAccount(dave.getUserId()).getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(-50));

        assertThrows(IllegalArgumentException.class, () ->
                walletService.transferFunds(transfer));
    }

    @Test
    void fundAccount_shouldCreditWallet() {
        CreateUserResponse alice = createUser("fund@example.com", "08010000008", "Fund");
        waitForAccount(alice.getUserId());

        authenticateAs("fund@example.com");

        FundingRequest funding = new FundingRequest();
        funding.setAmount(BigDecimal.valueOf(200));

        FundingResponse result = walletService.fundAccount(funding);
        assertEquals(new BigDecimal("200.00"), result.getNewBalance());
    }

    @Test
    void fundAccount_shouldFailForNonPositiveAmount() {
        CreateUserResponse alice = createUser("fund2@example.com", "08010000009", "Fund2");
        waitForAccount(alice.getUserId());

        authenticateAs("fund2@example.com");

        FundingRequest funding = new FundingRequest();
        funding.setAmount(BigDecimal.valueOf(0));

        assertThrows(IllegalArgumentException.class, () ->
                walletService.fundAccount(funding));
    }

    private CreateUserResponse createUser(String email, String phone, String firstName) {
        CreateUserRequest request = new CreateUserRequest();
        request.setEmail(email);
        request.setPhoneNumber(phone);
        request.setFirstName(firstName);
        return userService.createUser(request);
    }

    private Long getUserId(String email) {
        return userRepo.findByEmail(email).orElseThrow().getId();
    }

    private void authenticateAs(String email) {
        UserDetails userDetails = new User(email, "", Collections.emptyList());
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Account waitForAccount(Long userId) {
        String email = userRepo.findById(userId).orElseThrow().getEmail();
        return await().atMost(5, SECONDS).until(
                () -> accountRepo.findByUserEmail(email),
                Optional::isPresent
        ).get();
    }
}
