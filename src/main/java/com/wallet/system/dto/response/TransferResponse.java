package com.wallet.system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public class TransferResponse {
    private Long fromAccount;
    private BigDecimal fromBalance;
    private Long toAccount;
    private BigDecimal toBalance;
}
