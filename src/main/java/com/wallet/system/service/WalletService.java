package com.wallet.system.service;

import com.wallet.system.dto.response.AccountResponse;
import com.wallet.system.dto.request.FundingRequest;
import com.wallet.system.dto.response.FundingResponse;
import com.wallet.system.dto.request.TransferRequest;
import com.wallet.system.dto.response.TransferResponse;

import java.util.List;

public interface WalletService {
    TransferResponse transferFunds(TransferRequest request);

    FundingResponse fundAccount(FundingRequest request);

    List<AccountResponse> listAccounts();
}
