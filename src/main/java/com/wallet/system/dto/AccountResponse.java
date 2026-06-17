package com.wallet.system.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public class AccountResponse {
    private Long accountNumber;
    private String accountHolder;
    private BigDecimal balance;
}
