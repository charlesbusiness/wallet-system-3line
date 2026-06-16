package com.wallet.system.service;

import com.wallet.system.dto.CreateUserRequest;
import com.wallet.system.dto.CreateUserResponse;

public interface UserService {
    CreateUserResponse createUser(CreateUserRequest request);
}
