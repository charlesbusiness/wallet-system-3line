package com.wallet.system;

import com.wallet.system.dto.request.CreateUserRequest;
import com.wallet.system.dto.response.CreateUserResponse;
import com.wallet.system.model.Account;
import com.wallet.system.model.WalletBalance;
import com.wallet.system.repo.AccountRepo;
import com.wallet.system.repo.UserRepo;
import com.wallet.system.repo.WalletBalanceRepo;
import com.wallet.system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UserServiceImplTest {

    @Autowired
    private UserService userService;

    @Autowired
    private AccountRepo accountRepo;

    @Autowired
    private WalletBalanceRepo walletBalanceRepo;

    @Autowired
    private UserRepo userRepo;

    @Test
    void createUser_shouldCreateUserAccountAndWallet() throws Exception {
        CreateUserRequest request = new CreateUserRequest();
        request.setEmail("test@example.com");
        request.setPhoneNumber("08010000000");
        request.setFirstName("Test");
        CreateUserResponse response = userService.createUser(request);

        assertNotNull(response.getUserId());
        assertEquals("test@example.com", response.getEmail());

        Account account = waitForAccount(response.getUserId());
        assertNotNull(account);

        WalletBalance wallet = walletBalanceRepo.findByAccount(account).orElseThrow();
        assertEquals(new BigDecimal("0.00"), wallet.getAmount());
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
