package com.wallet.system.security;

import org.springframework.security.core.userdetails.User;

import java.util.Collections;

public class AuthenticatedUser extends User {

    public AuthenticatedUser(String email, String password) {
        super(email, password, Collections.emptyList());
    }
}
