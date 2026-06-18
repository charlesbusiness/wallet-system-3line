package com.wallet.system.security;

import lombok.Getter;
import org.springframework.security.core.userdetails.User;

import java.util.Collections;

@Getter
public class AuthenticatedUser extends User {

    private final int tokenVersion;

    public AuthenticatedUser(String email, String password, int tokenVersion) {
        super(email, password, Collections.emptyList());
        this.tokenVersion = tokenVersion;
    }
}
