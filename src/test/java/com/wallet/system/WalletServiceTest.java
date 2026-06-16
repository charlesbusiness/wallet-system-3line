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
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.UserService;
import com.wallet.system.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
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

    @Test
    void createUser_shouldCreateUserAccountAndWallet() {
        CreateUserRequest request = new CreateUserRequest();
        request.setEmail("test@example.com");
        request.setPhoneNumber("08010000000");
        request.setFirstName("Test");

        CreateUserResponse response = userService.createUser(request);

        assertNotNull(response.getUserId());
        assertEquals("test@example.com", response.getEmail());
        assertNotNull(response.getAccountNumber());
        assertEquals(new BigDecimal("0.00"), response.getBalance());
    }

    @Test
    void transferFunds_shouldTransferBalanceBetweenAccounts() {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("alice@example.com");
        req1.setPhoneNumber("08010000001");
        req1.setFirstName("Alice");
        CreateUserResponse alice = userService.createUser(req1);

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("bob@example.com");
        req2.setPhoneNumber("08010000002");
        req2.setFirstName("Bob");
        CreateUserResponse bob = userService.createUser(req2);

        fundAccount(alice.getAccountNumber(), BigDecimal.valueOf(500));

        TransferRequest transfer = new TransferRequest();
        transfer.setFromAccount(alice.getAccountNumber());
        transfer.setToAccount(bob.getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        TransferResponse result = walletService.transferFunds(transfer);

        assertEquals(new BigDecimal("400.00"), result.getFromBalance());
        assertEquals(new BigDecimal("100.00"), result.getToBalance());
    }

    @Test
    void transferFunds_shouldFailWhenInsufficientBalance() {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("alice2@example.com");
        req1.setPhoneNumber("08010000003");
        req1.setFirstName("Alice");
        CreateUserResponse alice = userService.createUser(req1);

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("bob2@example.com");
        req2.setPhoneNumber("08010000004");
        req2.setFirstName("Bob");
        CreateUserResponse bob = userService.createUser(req2);

        TransferRequest transfer = new TransferRequest();
        transfer.setFromAccount(alice.getAccountNumber());
        transfer.setToAccount(bob.getAccountNumber());
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(InsufficientBalanceException.class, () -> {
            walletService.transferFunds(transfer);
        });
    }

    @Test
    void transferFunds_shouldFailForNonExistentAccount() {
        TransferRequest transfer = new TransferRequest();
        transfer.setFromAccount(9999999999L);
        transfer.setToAccount(1000000000L);
        transfer.setAmount(BigDecimal.valueOf(100));

        assertThrows(AccountNotFoundException.class, () -> {
            walletService.transferFunds(transfer);
        });
    }

    @Test
    void transferFunds_shouldFailForNegativeAmount() {
        CreateUserRequest req1 = new CreateUserRequest();
        req1.setEmail("charlie@example.com");
        req1.setPhoneNumber("08010000005");
        req1.setFirstName("Charlie");
        CreateUserResponse c1 = userService.createUser(req1);

        CreateUserRequest req2 = new CreateUserRequest();
        req2.setEmail("dave@example.com");
        req2.setPhoneNumber("08010000006");
        req2.setFirstName("Dave");
        CreateUserResponse c2 = userService.createUser(req2);

        TransferRequest transfer = new TransferRequest();
        transfer.setFromAccount(c1.getAccountNumber());
        transfer.setToAccount(c2.getAccountNumber());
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
}
