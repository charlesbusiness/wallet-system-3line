package com.wallet.system.service;

import com.wallet.system.dto.request.CreateUserRequest;
import com.wallet.system.dto.response.CreateUserResponse;

public interface UserService {
    CreateUserResponse createUser(CreateUserRequest request);
}
