package com.wallet.system.exception;

import lombok.Getter;

@Getter
public class InvalidLoginException extends RuntimeException {
    private final int remainingAttempts;

    public InvalidLoginException(int remainingAttempts) {
        super("Invalid email or password");
        this.remainingAttempts = remainingAttempts;
    }
}
