package com.wallet.system.service.event;

import lombok.Getter;

@Getter
public class AccountCreationEvent {
    private final Long userId;
    private final String email;
    private final String rawPassword;

    public AccountCreationEvent(Long userId, String email, String rawPassword) {
        this.userId = userId;
        this.email = email;
        this.rawPassword = rawPassword;
    }
}
