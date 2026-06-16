package com.wallet.system.service.event;

import lombok.Getter;

@Getter
public class AccountCreationEvent {
    private final Long userId;
    private final String email;

    public AccountCreationEvent(Long userId, String email) {
        this.userId = userId;
        this.email = email;
    }
}
