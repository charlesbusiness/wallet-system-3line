# Wallet System

An intra-bank wallet transfer system built with Spring Boot 3.5.0. This system allows creating users with automatically generated wallet accounts and executing fund transfers between accounts within the same system.

---

## Table of Contents

- [Requirements](#requirements)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Domain Model](#domain-model)
- [API Reference](#api-reference)
  - [Login](#1-login)
  - [Create User](#2-create-user--generate-account)
  - [List Accounts](#3-list-accounts)
  - [Transfer Funds](#4-transfer-funds)
- [Setup & Run](#setup--run)
- [Testing](#testing)
- [Design Decisions](#design-decisions)
- [Error Handling](#error-handling)
- [Concurrency Strategy](#concurrency-strategy)
- [Future Enhancements](#future-enhancements)

---

## Requirements

### 1. Create User & Generate Account

Create a user and asynchronously provision a wallet account with a zero balance. Account generation runs in a background thread and the user is notified via email when complete.

- **Input:** User details (email, phone number, first name, last name)
- **Process:**
  1. Validate input and check for duplicate email
  2. Create a `User` record with status `PENDING`
  3. Publish an `AccountCreationEvent` to trigger async processing
  4. Return the user immediately (account generation continues in background)
  5. Async listener picks up the event:
     - Generate a unique 10-digit numeric account number
     - Create an `Account` linked to the user
     - Initialise a `WalletBalance` of 0.00 for the account
     - Update user status to `ACTIVE`
     - Send an email notification to the user with their account number
- **Output:** User created with `PENDING` status; email sent on completion
- **On failure:** User status set to `FAILED`, scheduled retry up to 3 attempts

### 2. Fund Transfer Between Accounts

Transfer funds between two accounts within the system.

- **Input:** Source account number, destination account number, transfer amount
- **Validations:**
  - Both accounts must exist
  - Transfer amount must be positive
  - Source account must have sufficient balance
  - Cannot transfer to the same account
- **Process:**
  1. Validate input
  2. Look up both accounts
  3. Lock wallets in consistent order (by account ID) to prevent deadlocks
  4. Debit source wallet
  5. Credit destination wallet
  6. Persist both within a single database transaction
- **Output:** Updated wallet balances for both accounts

---

## Assumptions

The following assumptions were made during the design and implementation of this system:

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

---

## Tech Stack

| Technology | Version / Detail |
|---|---|
| Java | 17+ |
| Spring Boot | 3.5.0 |
| Spring Web | REST controllers |
| Spring Data JPA | ORM / repositories |
| Spring Validation | Jakarta Bean Validation |
| H2 Database | In-memory (runtime) |
| Lombok | Boilerplate reduction |
| Maven | Build tool (with wrapper) |
| JUnit 5 | Testing framework |

---

## Architecture

Clean layered architecture with separation of concerns:

```
┌─────────────────────────────────────────────────────────┐
│                    Controller Layer                     │
│  AuthController  UserController  AccountController        │
│  TransferController                                          │
├─────────────────────────────────────────────────────────┤
│                    Service Layer                         │
│    UserService (int.)       WalletService (int.)         │
│    UserServiceImpl          WalletServiceImpl            │
│    AccountNumberGenerator   AccountRetryService          │
├─────────────────────────────────────────────────────────┤
│                    Event / Async Layer                    │
│    AccountCreationEvent  →  AccountCreationEventListener │
│         (async)              EmailService                │
├─────────────────────────────────────────────────────────┤
│                 Repository Layer (JPA)                   │
│    UserRepo     AccountRepo     WalletBalanceRepo        │
├─────────────────────────────────────────────────────────┤
│                   Model Layer (Entities)                  │
│    User  (status, retryCount, lastRetryAt)               │
│    Account         WalletBalance                         │
├─────────────────────────────────────────────────────────┤
│                 In-Memory Database (H2)                   │
└─────────────────────────────────────────────────────────┘
```

### Request Flow — Create User (Async)

```
POST /api/users
  │
  ▼
UserController
  │  @Valid CreateUserRequest
  ▼
UserServiceImpl.createUser()  (@Transactional)
  ├── Validate (no duplicate email)
  ├── Save User (status=PENDING)
  ├── Publish AccountCreationEvent
  └── Return response (status=PENDING)
         │
         ▼
    HTTP 201 Created

  ─ ─ ─ ASYNC ─ ─ ─

AccountCreationEventListener  (@Async, after commit)
  ├── Generate account number
  ├── Create Account + WalletBalance
  ├── Update User → ACTIVE
  └── EmailService.sendAccountCreated(email, account)
         │
         ▼
    "Your account 1000000001 is ready"
```

### Request Flow — Transfer (Synchronous)

```
POST /api/transfers
  │
  ▼
TransferController
  │  @Valid TransferRequest
  ▼
WalletServiceImpl.transferFunds()  (@Transactional)
  ├── Validate amount > 0
  ├── Lookup both accounts
  ├── Lock wallets (ordered by ID, PESSIMISTIC_WRITE)
  ├── Check sufficient balance
  ├── Debit source / Credit destination
  └── Return TransferResponse
         │
         ▼
    HTTP 200 OK
```

### Package Structure

```
src/main/java/com/wallet/system/
├── WalletSystemApplication.java          # Entry point (@EnableAsync, @EnableScheduling)
├── controller/                           # REST endpoints
│   ├── AuthController.java               # POST /api/auth/login
│   ├── UserController.java               # POST /api/users
│   ├── AccountController.java            # GET /api/accounts
│   └── TransferController.java           # POST /api/transfers
├── dto/                                  # Request/response DTOs
│   ├── CreateUserRequest.java            # Inbound: user creation
│   ├── CreateUserResponse.java           # Outbound: user created
│   ├── LoginRequest.java                 # Inbound: login
│   ├── LoginResponse.java                # Outbound: login result
│   ├── AccountResponse.java              # Outbound: account listing
│   ├── TransferRequest.java              # Inbound: transfer
│   └── TransferResponse.java             # Outbound: transfer result
├── exception/                            # Custom exceptions + handler
│   ├── AccountNotFoundException.java
│   ├── DuplicateResourceException.java
│   ├── GlobalExceptionHandler.java       # @RestControllerAdvice
│   └── InsufficientBalanceException.java
├── model/                                # JPA entities
│   ├── User.java                         # + status, retryCount, lastRetryAt
│   ├── UserStatus.java                   # PENDING, ACTIVE, FAILED enum
│   ├── Account.java
│   └── WalletBalance.java
├── repo/                                 # Spring Data repositories
│   ├── UserRepo.java
│   ├── AccountRepo.java
│   └── WalletBalanceRepo.java
└── service/                              # Business logic
    ├── AccountNumberGenerator.java       # Random 10-digit generator
    ├── AccountRetryService.java          # Scheduled retry for failed accounts
    ├── UserService.java                  # Interface
    ├── WalletService.java                # Interface
    ├── email/
    │   ├── EmailService.java             # Interface
    │   ├── SmtpEmailService.java         # SMTP implementation (conditional)
    │   ├── LoggingEmailService.java      # Fallback (logs to console)
    │   └── EmailProperties.java          # @ConfigurationProperties
    ├── event/
    │   ├── AccountCreationEvent.java     # Event record
    │   └── AccountCreationEventListener.java  # @Async listener
    └── impl/
        ├── UserServiceImpl.java          # Publishes event, returns PENDING
        └── WalletServiceImpl.java        # Transfer logic
```

---

## Domain Model

```
┌──────────────────┐       ┌───────────┐       ┌─────────────────┐
│      User        │       │  Account  │       │  WalletBalance   │
├──────────────────┤       ├───────────┤       ├─────────────────┤
│ id (PK)          │──1──→ │ id (PK)   │──1──→ │ id (PK)         │
│ email            │       │ account   │       │ amount (BigDec.) │
│ phoneNumber      │       │ number    │       │ version (@Vers.) │
│ firstName        │       │ user(FK)  │       │ account(FK,uniq) │
│ lastName         │       └───────────┘       └─────────────────┘
│ status (enum)    │
│ retryCount       │
│ lastRetryAt      │
└──────────────────┘
```

### Entity Details

| Entity | Table | Field | Type | Constraints |
|---|---|---|---|---|
| `User` | `users` | `id` | `Long` | PK, auto-generated |
| | | `email` | `String` | NOT NULL, UNIQUE |
| | | `phoneNumber` | `String` | NOT NULL |
| | | `firstName` | `String` | NOT NULL |
| | | `lastName` | `String` | NULLable |
| | | `status` | `UserStatus` (enum) | NOT NULL, default `PENDING` |
| | | `retryCount` | `Integer` | Default 0 |
| | | `lastRetryAt` | `LocalDateTime` | NULLable |
| `Account` | `accounts` | `id` | `Long` | PK, auto-generated |
| | | `accountNumber` | `Long` | NOT NULL, UNIQUE, 10 digits |
| | | `user` | `User` | NOT NULL, ManyToOne |
| `WalletBalance` | `wallet_balances` | `id` | `Long` | PK, auto-generated |
| | | `amount` | `BigDecimal(19,2)` | NOT NULL, default 0.00 |
| | | `version` | `Long` | Optimistic lock |
| | | `account` | `Account` | NOT NULL, UNIQUE, OneToOne |

---

## API Reference

Base URL: `http://localhost:9090/api`

---

### 1. Login

**`POST /api/auth/login`**

Authenticates a user and returns a JWT token required for protected endpoints.

#### Request Body

```json
{
  "email": "jane.doe@example.com",
  "password": "aB3xK9mQ2pL1"
}
```

#### Success Response (200 OK)

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "email": "jane.doe@example.com",
  "firstName": "Jane",
  "lastName": "Doe"
}
```

#### Error Responses

| Status | Condition |
|---|---|
| `401 Unauthorized` | Invalid email or password |

```json
// 401 Unauthorized
{
  "error": "Invalid email or password"
}
```

---

### 2. Create User & Generate Account

**`POST /api/users`**

Creates a user, generates a unique 10-digit account number, and initialises a wallet with a zero balance.

#### Request Body

```json
{
  "email": "jane.doe@example.com",
  "phoneNumber": "08012345678",
  "firstName": "Jane",
  "lastName": "Doe"
}
```

The password is **system-generated** — the admin does not provide one. The generated password is returned in the response and also included in the welcome email sent on account creation.

#### Validation Rules

| Field | Rule |
|---|---|
| `email` | Required, must be a valid email format |
| `phoneNumber` | Required |
| `firstName` | Required, max 50 characters |
| `lastName` | Optional, max 50 characters |

#### Success Response (201 Created)

```json
{
  "userId": 1,
  "email": "jane.doe@example.com",
  "phoneNumber": "08012345678",
  "firstName": "Jane",
  "lastName": "Doe",
  "password": "aB3xK9mQ2pL1",
  "status": "PENDING",
  "accountNumber": null,
  "balance": null
}
```

Account generation is in progress. The user will receive an email notification with their generated password and account number once it is ready.

#### Error Responses

| Status | Condition |
|---|---|
| `400 Bad Request` | Validation failures (missing/invalid fields) |
| `409 Conflict` | Email already exists |

```json
// 400 Bad Request — Validation errors
{
  "email": "Email must be valid",
  "firstName": "First name is required"
}
```

```json
// 409 Conflict — Duplicate email
{
  "error": "Email already exists: jane.doe@example.com"
}
```

---

### 3. List Accounts

**`GET /api/accounts`**

Returns all active accounts with their account numbers, account holder names, and current balances. Requires authentication.

#### Headers

| Header | Value |
|---|---|
| `Authorization` | `Bearer <jwt-token>` |

#### Success Response (200 OK)

```json
[
  {
    "accountNumber": 1000000001,
    "accountHolder": "Jane Doe",
    "balance": 500.00
  },
  {
    "accountNumber": 1000000002,
    "accountHolder": "John Smith",
    "balance": 250.00
  }
]
```

---

### 4. Transfer Funds

**`POST /api/transfers`**

Transfers funds between two accounts within the system. Requires authentication.

#### Headers

| Header | Value |
|---|---|
| `Authorization` | `Bearer <jwt-token>` |

#### Request Body

```json
{
  "fromAccount": 1000000001,
  "toAccount": 1000000002,
  "amount": 250.00
}
```

#### Validation Rules

| Field | Rule |
|---|---|
| `fromAccount` | Required, must exist in the system |
| `toAccount` | Required, must exist in the system |
| `amount` | Required, must be positive (> 0) |

#### Success Response (200 OK)

```json
{
  "fromAccount": 1000000001,
  "fromBalance": 250.00,
  "toAccount": 1000000002,
  "toBalance": 250.00
}
```

#### Error Responses

| Status | Condition |
|---|---|
| `400 Bad Request` | Validation failures, insufficient balance, same-account transfer |
| `404 Not Found` | Source or destination account does not exist |
| `409 Conflict` | Concurrent modification detected (retry advised) |

```json
// 400 Bad Request — Insufficient balance
{
  "error": "Insufficient balance in account: 1000000001"
}
```

```json
// 404 Not Found — Account does not exist
{
  "error": "Source account not found: 9999999999"
}
```

```json
// 409 Conflict — Concurrent modification
{
  "error": "Wallet balance changed during transfer. Please retry."
}
```

---

## Setup & Run

### Prerequisites

- Java 17 or later
- Maven (or use the included wrapper `./mvnw`)

### Quick Start (Portable — no Docker)

Build once, run anywhere:

```bash
# Build the fat JAR
./mvnw clean package -DskipTests

# Run on any machine with Java 17+
java -jar target/system-0.0.1-SNAPSHOT.jar
```

The server starts on **port 9090** using the default H2 in-memory database. No external services required.

### Run Tests

```bash
./mvnw test
```

### Run via Maven (development)

```bash
./mvnw spring-boot:run
```

### Run via Docker Compose (PostgreSQL)

```bash
cp .env.example .env
docker compose up --build
```

This starts PostgreSQL + the app. The app connects to the `db` service using the credentials in `.env`.

### H2 Console (local mode only)

Available at `http://localhost:9090/h2-console` when running locally with H2.

| Setting | Value |
|---|---|
| JDBC URL | `jdbc:h2:mem:testdb` |
| Username | `sa` |
| Password | *(blank)* |

---

## Testing

The project includes 5 integration tests in `WalletServiceTest.java`:

| Test | Description |
|---|---|
| `createUser_shouldCreateUserAccountAndWallet` | Creates a user and verifies the account number and zero balance |
| `transferFunds_shouldTransferBalanceBetweenAccounts` | Transfers 100 between two funded accounts and verifies balances |
| `transferFunds_shouldFailWhenInsufficientBalance` | Verifies rejection when source has insufficient funds |
| `transferFunds_shouldFailForNonExistentAccount` | Verifies 404 when an account does not exist |
| `transferFunds_shouldFailForNegativeAmount` | Verifies rejection of non-positive transfer amounts |

Tests use `@SpringBootTest` with `@DirtiesContext` to reset the database after each test method.

### Running Tests

```bash
./mvnw test
```

---

## Design Decisions

### Account Number Generation

- **10-digit numeric format** — No string prefix, purely numeric (`Long` type)
- **SecureRandom-based generation** — Uses `java.security.SecureRandom` to generate random numbers between 1,000,000,000 and 9,999,999,999
- **Uniqueness checking** — Queries the database to verify uniqueness, retries up to 20 times on collision
- **Database constraint** — `UNIQUE` constraint on `account_number` column as a safety net

### Why Random Over Sequential?

| Approach | Pros | Cons |
|---|---|---|
| Sequential (AtomicLong) | Simple, guaranteed unique | Predictable, exposes growth rate |
| Random (SecureRandom) | Non-predictable, realistic | Requires collision check, retry logic |
| UUID | Globally unique | Not numeric, longer |

Chose random generation for realistic 10-digit account numbers that don't reveal system usage patterns.

### Async Account Generation with Retry

Account generation is decoupled from user creation via an event-driven, asynchronous architecture:

1. **User created immediately** — The API responds quickly with a `PENDING` status. The client is not blocked waiting for account generation.

2. **Background processing** — An `@Async` `@TransactionalEventListener` picks up the `AccountCreationEvent` after the user creation transaction commits. This ensures the user is persisted before any async work begins.

3. **Email notification** — On success, the user receives an email with their account number. An `EmailService` interface abstracts the delivery mechanism:
   - **`SmtpEmailService`** — Activates when `app.email.smtp.host` is configured (production).
   - **`LoggingEmailService`** — Fallback that logs to console (assessment/local development).

4. **Scheduled retry** — A `@Scheduled` job runs every 60 seconds, picks up users with `FAILED` status and retries account generation (up to 3 attempts). This handles transient failures (e.g., database connection hiccups) without losing data.

5. **No orphaned partial state** — If account generation permanently fails, the user record remains with `FAILED` status and a retry count, providing visibility into the issue.

### Ordered Pessimistic Locking for Transfers

To prevent deadlocks in concurrent transfers:

1. Both wallets are locked with `PESSIMISTIC_WRITE` at the database level
2. Locks are always acquired in ascending account ID order
3. This ensures consistent lock ordering across all transfers, eliminating circular wait conditions

### Layered Exception Handling

- **Global exception handler** (`@RestControllerAdvice`) maps all exceptions to consistent JSON error responses
- **Validation errors** return field-level error messages (400)
- **Business logic errors** return descriptive messages (400, 404, 409)
- **Concurrency errors** suggest client-side retry (409)
- **Unhandled exceptions** return a generic 500 response

### Why Service Interfaces?

Service interfaces (`UserService`, `WalletService`) with separate implementations (`UserServiceImpl`, `WalletServiceImpl`) provide:

- **Testability** — Easy mocking for unit tests
- **Loose coupling** — Controllers depend on abstractions, not concrete classes
- **Flexibility** — Implementation can be swapped without changing contracts

---

## Error Handling

All errors return a consistent JSON structure:

### Validation Errors (400)

```json
{
  "fieldName": "Error message",
  "anotherField": "Another error message"
}
```

### Business Logic Errors

```json
{
  "error": "Descriptive error message"
}
```

### Error Codes Summary

| HTTP Status | Scenarios |
|---|---|---|
| `200 OK` | Successful transfer, account listing, login |
| `201 Created` | Successful user creation |
| `400 Bad Request` | Validation failure, insufficient balance, same-account transfer, non-positive amount |
| `401 Unauthorized` | Invalid email or password |
| `404 Not Found` | Source or destination account not found |
| `409 Conflict` | Duplicate email, data integrity violation, concurrent modification |
| `429 Too Many Requests` | Rate limit exceeded |
| `500 Internal Server Error` | Unexpected errors |

---

## Concurrency Strategy

The system uses a layered approach to concurrency safety:

### 1. Database-Level Locking

**`WalletBalanceRepo.findByAccountId(Long)`** uses `@Lock(LockModeType.PESSIMISTIC_WRITE)` to acquire an exclusive database lock on the wallet row. This prevents concurrent transactions from reading or modifying the same wallet simultaneously.

### 2. Ordered Lock Acquisition

Wallets are locked in ascending `account.id` order to prevent deadlocks:

```
Transfer A: Account 1 → Account 3    Lock: 1 then 3
Transfer B: Account 2 → Account 1    Lock: 1 then 2
                                    (not: 2 then 1 — would deadlock)
```

### 3. Optimistic Locking

`WalletBalance` includes a `@Version` annotated `version` field. If a concurrent modification somehow bypasses pessimistic locking, the version check at flush time causes an `ObjectOptimisticLockingFailureException`, resulting in a `409 Conflict` response advising retry.

---

## Future Enhancements

- **Deposit / Withdraw endpoints** — Allow funding accounts before testing transfers
- **Transaction history** — Audit log of all transfers with pagination and filtering
- **Idempotency keys** — Safe retry handling for transfer requests
- **OpenAPI / Swagger** — Interactive API documentation
- **Currency support** — Multi-currency accounts with FX conversion
- **Authentication & authorisation** — JWT-based user sessions
- **External account transfers** — Integration with other banks via API
- **Notification service** — Email/SMS alerts on transfer completion
- **Metrics & monitoring** — Transfer volume, latency, error rates

---

## Project Info

| Attribute | Value |
|---|---|
| Group | `com.wallet` |
| Artifact | `system` |
| Version | `0.0.1-SNAPSHOT` |
| Spring Boot | `3.5.0` |
| Java | `17` |
| Database | H2 (in-memory) |
