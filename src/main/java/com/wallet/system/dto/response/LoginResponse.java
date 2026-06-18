package com.wallet.system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResponse {
    private String token;
    private String email;
    private String firstName;
    private String lastName;
    private boolean passwordChangeRequired;

    public static LoginResponse passwordChangeRequired(String email, String firstName, String lastName) {
        return new LoginResponse(null, email, firstName, lastName, true);
    }
}
