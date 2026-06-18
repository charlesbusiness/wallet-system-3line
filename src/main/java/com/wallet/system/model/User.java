package com.wallet.system.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String phoneNumber;

    @Column(nullable = false)
    private String firstName;

    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status = UserStatus.PENDING;

    private Integer retryCount = 0;

    private LocalDateTime lastRetryAt;

    @Column(nullable = false)
    private String password;

    private LocalDateTime passwordExpiresAt;

    private int tokenVersion = 0;

    public User(String email, String phoneNumber, String firstName, String lastName, String password) {
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.firstName = firstName;
        this.lastName = lastName;
        this.password = password;
        this.status = UserStatus.PENDING;
        this.retryCount = 0;
    }

    public void initExpiry(int defaultExpiryDays) {
        this.passwordExpiresAt = LocalDateTime.now().plusDays(defaultExpiryDays);
    }

    public boolean isPasswordChangeRequired() {
        return passwordExpiresAt != null;
    }

    public boolean isDefaultPasswordExpired() {
        return passwordExpiresAt != null && passwordExpiresAt.isBefore(LocalDateTime.now());
    }

    public void renewDefaultPassword(String encodedPassword, int expiryDays) {
        this.password = encodedPassword;
        this.passwordExpiresAt = LocalDateTime.now().plusDays(expiryDays);
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        this.passwordExpiresAt = null;
        this.tokenVersion++;
    }

    public void incrementTokenVersion() {
        this.tokenVersion++;
    }

    public void activate() {
        this.status = UserStatus.ACTIVE;
        this.retryCount = 0;
        this.lastRetryAt = null;
    }

    public void fail() {
        this.status = UserStatus.FAILED;
        this.retryCount = (this.retryCount == null ? 0 : this.retryCount) + 1;
        this.lastRetryAt = LocalDateTime.now();
    }

    public void recordRetry() {
        this.retryCount = (this.retryCount == null ? 0 : this.retryCount) + 1;
        this.lastRetryAt = LocalDateTime.now();
    }
}
