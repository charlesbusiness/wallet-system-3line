package com.wallet.system.service.email;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.email")
@Getter
@Setter
public class EmailProperties {
    private String from = "noreply@wallet-system.com";
    private Smtp smtp = new Smtp();

    @Getter
    @Setter
    public static class Smtp {
        private String host;
        private int port = 587;
        private String username;
        private String password;
    }
}
