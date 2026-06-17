package com.wallet.system.service;

import com.wallet.system.dto.LoginRequest;
import com.wallet.system.dto.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);
}
