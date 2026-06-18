package com.wallet.system.dto.response;

import com.wallet.system.model.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
public class CreateUserResponse {
    private Long userId;
    private String email;
    private String phoneNumber;
    private String firstName;
    private String lastName;
    private String password;
    private UserStatus status;
    private Long accountNumber;
    private BigDecimal balance;
}
