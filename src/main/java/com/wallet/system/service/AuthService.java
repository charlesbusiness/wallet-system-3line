package com.wallet.system.service;

import com.wallet.system.dto.request.ChangePasswordRequest;
import com.wallet.system.dto.request.LoginRequest;
import com.wallet.system.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    void changePassword(ChangePasswordRequest request);
}
