# Architecture

## Token Strategy

The application uses two token layers:

- `Access token` is a signed JWT with a short TTL.
- `Refresh token` is a signed JWT with a longer TTL and a persisted DB record.

Immediate revoke is handled with `users.token_version`.

- Every access token carries `ver` in its claims.
- On every protected request, the filter validates the JWT signature and then compares `ver` with the current `users.token_version`.
- When revoke happens, `token_version` is incremented. That invalidates all issued access tokens immediately without waiting for expiration.

Refresh token state is stored in the `refresh_tokens` table.

- `jti` is unique and indexed.
- `token_hash` stores SHA-256 of the full JWT string.
- `status` tracks `ACTIVE`, `USED`, or `REVOKED`.
- Refresh lookup is fast because it uses `jti` first, then verifies the hash and status.

## Sequence Diagrams

### 1. Login And Issue Token Pair

```mermaid
sequenceDiagram
    actor Client
    participant AuthController
    participant AuthService
    participant UserRepo
    participant JwtTokenService
    participant RefreshRepo

    Client->>AuthController: POST /api/auth/login
    AuthController->>AuthService: login(username, password)
    AuthService->>UserRepo: findByUsername
    AuthService->>JwtTokenService: issue access token
    AuthService->>JwtTokenService: issue refresh token
    AuthService->>RefreshRepo: save refresh token record
    AuthService-->>AuthController: token pair
    AuthController-->>Client: 200 OK
```

### 2. Refresh Access Token

```mermaid
sequenceDiagram
    actor Client
    participant AuthController
    participant AuthService
    participant JwtTokenService
    participant RefreshRepo
    participant UserRepo

    Client->>AuthController: POST /api/auth/refresh
    AuthController->>AuthService: refresh(refreshToken)
    AuthService->>JwtTokenService: verify refresh JWT
    AuthService->>RefreshRepo: findByJti
    AuthService->>UserRepo: verify tokenVersion and enabled
    AuthService->>RefreshRepo: mark old token USED
    AuthService->>JwtTokenService: issue new access token
    AuthService->>JwtTokenService: issue new refresh token
    AuthService->>RefreshRepo: save new refresh token record
    AuthService-->>Client: 200 OK
```

### 3. Revoke Token

```mermaid
sequenceDiagram
    actor AdminOrEmployee
    participant AuthController
    participant AuthService
    participant UserRepo
    participant RefreshRepo

    AdminOrEmployee->>AuthController: POST /api/auth/revoke
    AuthController->>AuthService: revoke current user
    AuthService->>UserRepo: increment tokenVersion
    AuthService->>RefreshRepo: mark active refresh tokens REVOKED
    AuthService-->>AdminOrEmployee: 200 OK
```

## Runtime Safety

- Expired access token returns `401`.
- Revoked refresh token returns `401`.
- Malformed or tampered token returns `400` or `401` depending on the failure point.
- Protected endpoints never use server session state.

## Demo Credentials

- Admin: `admin / admin123`
- Employee: `employee / employee123`
