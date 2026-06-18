# Wallet System

An intra-bank wallet transfer system built with Spring Boot 3.5.0. Users are onboarded by an admin (system generates a password and account number), authenticate via JWT, and transfer funds between internal accounts. Includes login attempt tracking with lockout, password expiry, account funding, caching, and rate limiting.

## Assumptions

### 1. Admin-Onboarded Users (Self-Registration Not Assumed)

The use case does not state whether a user can onboard themselves. The system assumes an **admin onboards users**, meaning:

- When an admin registers a user, the system generates a password and sends it to the user along with their account number and welcome email.
- The user does not set their own password at registration time.

### 2. Registration Endpoint Not Role-Protected

The `POST /api/users` endpoint is **not protected by admin roles or authorization**. Adding role-based access control is outside the scope of this assessment, so the endpoint remains publicly accessible.

### 3. Authentication Required for Transfers

Before a transfer can be executed, the caller **must be authenticated**. The system enforces this via Spring Security — the `POST /api/transfers` endpoint requires a valid JWT token obtained from the `POST /api/auth/login` endpoint.

### 4. Internal Transfers Only (Both Accounts in System)

Transfers are **internal** — both the source and destination accounts must exist within the system. There is no integration with external banks or accounts outside this wallet system. The API validates that both `fromAccount` and `toAccount` exist before processing any transfer.

### 5. Account Listing for Transfer Reference

A `GET /api/accounts` endpoint lists all active accounts with their numbers and balances, so authenticated users can discover available destination accounts for transfers.

### 6. Single Currency

All transfers use a single currency. No FX conversion is needed.

### 7. System-Generated Passwords Logged in Plaintext (End-to-End Testing)

When SMTP email is not configured, generated passwords are written to log files in plaintext via the `LoggingEmailService` fallback. This is a deliberate design choice to facilitate end-to-end testing in environments where email delivery is unavailable (e.g., local development, CI). In production, enabling SMTP (`APP_EMAIL_ENABLED=true`) sends the password via email only without logging it.

## Technology Used

| Technology | Version |
|---|---|
| Java | 17+ |
| Spring Boot | 3.5.0 |
| Spring Data JPA, Web, Validation, Security | — |
| H2 Database | file-based (default) |
| PostgreSQL | via Docker Compose |
| Liquibase | DB schema migrations |
| Caffeine | In-memory caching |
| Lombok | Boilerplate reduction |
| Maven | Build (wrapper included) |
| JUnit 5 | Testing |

## Features Implemented

- **User creation** — Admin creates a user; system generates a password and 10-digit account number. Account provisioning runs asynchronously with scheduled retry (up to 3 attempts). User receives email/log notification on completion.
- **JWT authentication** — Stateless auth via `POST /api/auth/login`. Returns a JWT token for protected endpoints.
- **Token invalidation on re-login** — Each login increments the user's `tokenVersion` stored in the JWT claims. The `JwtAuthenticationFilter` compares the token's version against the user's current version on every request. Re-logging in invalidates all previously issued tokens, preventing token reuse.
- **Login attempt tracking & lockout** — Failed attempts tracked in a Caffeine cache (configurable max attempts and lockout duration). Locked accounts are rejected with `429 Too Many Requests`.
- **Password expiry & forced reset** — System-generated passwords expire after a configurable number of days (`app.password.default-expiry-days`). Expired default passwords are silently renewed and re-emailed on login. Users must call `POST /api/auth/change-password` to set a permanent password.
- **Fund transfers** — Ordered pessimistic write locks (by account ID) prevent deadlocks. Optimistic locking (`@Version`) serves as a fallback. Validates balance, account existence, and self-transfers.
- **Account listing** — Returns all active accounts with balances. N+1 query fixed with `JOIN FETCH`. Batch-loads balances via `findByAccountIn()`. Results cached with Caffeine (1-hour TTL).
- **Account funding** — `POST /api/accounts/fund` credits the authenticated user's wallet. Uses pessimistic write lock and invalidates the account list cache.
- **Rate limiting** — Custom `@RateLimit` annotation backed by a `ConcurrentHashMap` sliding window.
- **Standardised API responses** — All endpoints return `{ status: boolean, message: string, data: object|null }` via `ApiResponse<T>`.
- **File-based H2 by default** — Persistent local database (`./data/walletdb`). PostgreSQL via Docker Compose with `.env` overrides.
- **Logging** — Daily rolling file appender (`logs/log-YYYYMMdd.log`, 30-day retention, 1 GB cap).
- **Error handling** — `@RestControllerAdvice` maps all exceptions to consistent JSON responses. Unknown routes return 404 via `NoHandlerFoundException`.

## How to Run

### Prerequisites

- Java 17+
- Maven (wrapper `./mvnw` included)

### Build

```bash
./mvnw clean package -DskipTests
```

### Run (local — H2)

```bash
./mvnw spring-boot:run
```

Server starts on port 9090 with file-based H2 persistence. H2 Console at `http://localhost:9090/h2-console` (JDBC URL: `jdbc:h2:file:./data/walletdb`, user: `sa`, blank password).

### Run (The Application and PostgreSQL via Docker Compose)

```bash
cp .env.example .env
docker compose up --build
```

### Run tests

```bash
./mvnw test
```

### Environment variables

| Variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `9090` | HTTP server port |
| `SPRING_DATASOURCE_URL` | `jdbc:h2:file:./data/walletdb` | JDBC URL (H2 default, overridden by Compose) |
| `SPRING_DATASOURCE_USERNAME` | `sa` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | *(empty)* | DB password |
| `APP_JWT_SECRET` | *(required)* | JWT signing key (min 256 bits) |
| `APP_JWT_EXPIRATION_MS` | `86400000` | JWT token TTL |
| `APP_LOGIN_MAX_ATTEMPTS` | `5` | Failed login attempts before lockout |
| `APP_LOGIN_LOCKOUT_DURATION_MINUTES` | `15` | Lockout duration |
| `APP_PASSWORD_DEFAULT_EXPIRY_DAYS` | `7` | Days before a system-generated password expires |
| `APP_EMAIL_ENABLED` | `false` | Enable SMTP email delivery |
| `APP_EMAIL_SMTP_HOST` | — | SMTP server hostname |
| `APP_EMAIL_SMTP_PORT` | `587` | SMTP server port |
| `APP_EMAIL_SMTP_USERNAME` | — | SMTP username |
| `APP_EMAIL_SMTP_PASSWORD` | — | SMTP password |
| `APP_EMAIL_FROM` | `noreply@wallet-system.com` | From address |

## API Endpoint Summary

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/api/auth/login` | No | Authenticate and receive JWT |
| `POST` | `/api/auth/change-password` | No | Set a permanent password (validates current password) |
| `POST` | `/api/users` | No | Create a user (admin onboards) |
| `GET` | `/api/accounts` | Yes | List all active accounts with balances |
| `POST` | `/api/accounts/fund` | Yes | Credit the authenticated user's wallet |
| `POST` | `/api/transfers` | Yes | Transfer funds between accounts |

All responses follow `{ status: boolean, message: string, data: object|null }` format. See `Implementation.md` for detailed request/response examples.

## Project Structure

```
src/main/java/com/wallet/system/
├── WalletSystemApplication.java          # @EnableAsync, @EnableScheduling
├── cache/                                # Caffeine caches
│   ├── AccountCache.java                 # 1-hour TTL
│   ├── LoginAttemptCache.java            # 15-min TTL
│   └── UserDetailsCache.java             # 5-min TTL
├── config/
│   ├── SecurityConfig.java               # Spring Security + JWT filter
│   └── annotation/
│       ├── RateLimit.java                # @RateLimit annotation
│       └── RateLimitAspect.java          # Sliding-window rate limiter
├── controller/                           # REST controllers
│   ├── AccountController.java            # GET /api/accounts, POST /api/accounts/fund
│   ├── AuthController.java               # POST /api/auth/login, /change-password
│   ├── TransferController.java           # POST /api/transfers
│   └── UserController.java               # POST /api/users
├── dto/                                  # Request/response DTOs
│   ├── ApiResponse.java                  # Unified response wrapper
│   ├── request/                          # 5 request DTOs
│   └── response/                         # 5 response DTOs
├── exception/                            # Custom exceptions + GlobalExceptionHandler
├── model/                                # JPA entities: User, Account, WalletBalance
├── repo/                                 # Spring Data repositories
├── security/                             # JWT provider, filter, UserDetailsService
└── service/                              # Interfaces + impl + email + events
    ├── impl/                             # Business logic (Auth, User, Wallet)
    ├── email/                            # EmailService, SmtpEmailService, LoggingEmailService
    └── event/                            # AccountCreationEvent + listener
```
