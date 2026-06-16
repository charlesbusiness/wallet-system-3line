package com.wallet.system.service;

import com.wallet.system.dto.TransferRequest;
import com.wallet.system.dto.TransferResponse;

public interface WalletService {
    TransferResponse transferFunds(TransferRequest request);
}
