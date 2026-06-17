package com.wallet.system.exception;

import lombok.Getter;

@Getter
public class AccountLockedException extends RuntimeException {
    private final long remainingLockoutMinutes;

    public AccountLockedException(long remainingLockoutMinutes) {
        super( "Account locked. Try again in " + remainingLockoutMinutes + " minute(s)");
        this.remainingLockoutMinutes = remainingLockoutMinutes;
    }
}
