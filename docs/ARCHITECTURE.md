# Architecture

## The big picture

```mermaid
flowchart LR
    Client["Client<br/>Swagger UI, curl or a React app"] -->|"HTTP + JSON<br/>Authorization: Bearer JWT"| Security
    subgraph API["Spring Boot API"]
        Security["Security filter<br/>reads the JWT"] --> Controller["Controllers<br/>HTTP in and out"]
        Controller --> Service["Services<br/>business rules"]
        Service --> Repository["Repositories<br/>Spring Data JPA"]
    end
    Repository -->|SQL| DB[("PostgreSQL")]
    Flyway["Flyway migrations"] -.creates the schema.-> DB
```

| Layer          | Package(s)                           | Responsibility                                                                    |
| -------------- | ------------------------------------ | --------------------------------------------------------------------------------- |
| Security       | `security`                           | Reads the token, decides who may call what                                        |
| Controller     | `*Controller` in each module         | Translates HTTP to a method call and back. **No rules here.**                     |
| Service        | `*Service` in each module            | Business rules and transactions                                                   |
| Repository     | `*Repository` in each module         | Reads and writes the database (Spring Data writes the implementation)             |
| Entity         | `User`, `Account`, `Asset`, ...      | Classes mapped to tables, with the rules that protect their own data              |
| DTO            | `dto` packages (Java records)        | The exact shape of what comes in and goes out of the API                          |
| Errors         | `exception`                          | One handler that gives every error the same JSON shape                            |

Code is grouped **by feature** (`account`, `investment`...) instead of by technical layer, so everything about accounts lives together.

## Data model

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    ACCOUNTS ||--o{ TRANSACTIONS : "statement lines"
    ACCOUNTS ||--o{ POSITIONS : holds
    ACCOUNTS ||--o{ ORDERS : places
    ASSETS ||--o{ POSITIONS : "is held as"
    ASSETS ||--o{ ORDERS : "is traded in"

    USERS {
        bigint id PK
        string email UK
        string password_hash
        string role "USER or ADMIN"
    }
    ACCOUNTS {
        bigint id PK
        bigint owner_id FK
        numeric balance "CHECK balance >= 0"
    }
    ASSETS {
        bigint id PK
        string symbol UK
        numeric price
    }
    TRANSACTIONS {
        bigint id PK
        bigint account_id FK
        string type "DEPOSIT, WITHDRAWAL, BUY, SELL"
        numeric amount
        numeric balance_after
    }
    POSITIONS {
        bigint id PK
        bigint account_id FK
        bigint asset_id FK
        bigint quantity
        numeric average_price
    }
    ORDERS {
        bigint id PK
        string type "BUY or SELL"
        bigint quantity
        numeric unit_price
        numeric realized_profit "only on SELL"
    }
```

`positions` has one row per (account, asset); it is deleted when the quantity reaches zero. `transactions` and `orders` are only ever inserted, never changed.

## What happens when someone buys an asset

```mermaid
sequenceDiagram
    participant C as Client
    participant F as JwtAuthenticationFilter
    participant K as InvestmentController
    participant S as InvestmentService
    participant DB as PostgreSQL

    C->>F: POST /accounts/1/orders (Bearer token)
    F->>F: validates the token, puts the user in the request
    F->>K: request continues
    K->>K: @Valid checks symbol, type and quantity
    K->>S: placeOrder(userId from the token, 1, request)
    Note over S,DB: ONE database transaction starts
    S->>DB: SELECT account WHERE id = 1 AND owner = userId FOR UPDATE
    S->>DB: SELECT asset WHERE symbol = 'PETR4'
    S->>S: total = price x quantity
    S->>S: account.withdraw(total)  (INSUFFICIENT_FUNDS if not enough)
    S->>DB: UPSERT position (new weighted average price)
    S->>DB: INSERT transaction (BUY) and order
    Note over S,DB: COMMIT: everything is saved, or nothing is
    S-->>K: OrderResponse
    K-->>C: 201 Created + JSON
```

If anything fails in the middle (for example the balance is too low), the transaction **rolls back** and the database is exactly as it was.

## Security

1. `POST /auth/login` checks the password (BCrypt) and returns a signed **JWT** containing the user id, email and role.
2. For every later request, `JwtAuthenticationFilter` reads `Authorization: Bearer <token>`, verifies the signature and expiry, and stores the user in the request. It never rejects a request itself.
3. `SecurityConfig` holds the rules, checked top to bottom: public routes, ADMIN-only routes, everything else needs a logged user.
4. Errors from this stage (`401`, `403`) are written by `RestAuthenticationEntryPoint` / `RestAccessDeniedHandler` in the same JSON shape as every other error.

The user id used by controllers always comes from the **token**, never from the URL or the body. Repositories look accounts up by id **and** owner, so another user's account behaves as if it did not exist (`404`).

## Money rules

- `BigDecimal` everywhere. `0.10 + 0.20` is exactly `0.30` (with `double` it is `0.30000000000000004`).
- **Average price** after buying: `(oldQuantity x oldAverage + boughtQuantity x price) / (oldQuantity + boughtQuantity)`. Example: 10 at 35.00 plus 10 at 40.00 gives 37.50. Selling keeps the average.
- **Realized profit** of a sale: `received - quantity x averagePrice`.
- **Unrealized profit** in the portfolio: `quantity x currentPrice - quantity x averagePrice`.
- All of this arithmetic lives in `PortfolioMath`, a plain class with no Spring, covered by unit tests.

### Consistency in three layers

| Layer          | Mechanism                                                                         |
| -------------- | --------------------------------------------------------------------------------- |
| Entity         | `Account.withdraw` refuses to go below zero                                       |
| Transaction    | `@Transactional` makes the whole operation atomic; `FOR UPDATE` serializes access to one account |
| Database       | `CHECK (balance >= 0)`, `UNIQUE (account_id, asset_id)`, foreign keys             |

## Endpoint reference

Base path `/api/v1`. Errors follow [the error format](#errors). Money values are JSON numbers with 2 decimal places.

### `GET /health` (public)

Response `200`:
```json
{ "status": "UP" }
```

### `POST /auth/register` (public)

Request:
```json
{ "name": "Ana Lima", "email": "ana@example.com", "password": "Senha1234" }
```
Password rules: 8 to 64 characters, with a lowercase letter, an uppercase letter and a number.

Response `201`:
```json
{ "id": 1, "name": "Ana Lima", "email": "ana@example.com", "role": "USER", "createdAt": "2026-10-16T14:00:00Z" }
```
Errors: `400 VALIDATION_ERROR` (with an `errors` object per field), `409 EMAIL_ALREADY_REGISTERED`.

### `POST /auth/login` (public)

Request:
```json
{ "email": "ana@example.com", "password": "Senha1234" }
```
Response `200`:
```json
{
  "accessToken": "eyJhbGciOi...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": { "id": 1, "name": "Ana Lima", "email": "ana@example.com", "role": "USER", "createdAt": "2026-10-16T14:00:00Z" }
}
```
Errors: `401 INVALID_CREDENTIALS` (same answer for unknown email and wrong password).

### `GET /users/me`

Response `200`: the same `user` object as above.

### `POST /accounts`

Request: `{ "name": "Main account" }`

Response `201`:
```json
{ "id": 1, "name": "Main account", "balance": 0.00, "createdAt": "2026-10-16T14:05:00Z" }
```

### `GET /accounts` and `GET /accounts/{id}`

Response `200`: a list of accounts, or one account, as above. Another user's account answers `404 ACCOUNT_NOT_FOUND`.

### `POST /accounts/{id}/deposits` and `POST /accounts/{id}/withdrawals`

Request:
```json
{ "amount": 1000.50, "description": "Salary" }
```
`amount` is required, at least `0.01`, at most 2 decimal places. `description` is optional (200 characters).

Response `201`:
```json
{
  "id": 1, "type": "DEPOSIT", "amount": 1000.50, "balanceAfter": 1000.50,
  "description": "Salary", "assetSymbol": null, "createdAt": "2026-10-16T14:06:00Z"
}
```
Errors: `400 VALIDATION_ERROR`, `404 ACCOUNT_NOT_FOUND`, and for withdrawals `422 INSUFFICIENT_FUNDS`.

### `GET /accounts/{id}/transactions?type=&page=0&size=20`

`type` is optional (`DEPOSIT`, `WITHDRAWAL`, `BUY`, `SELL`). `size` is limited to 100. Newest first.

Response `200`:
```json
{
  "content": [ { "id": 2, "type": "WITHDRAWAL", "amount": 200.25, "balanceAfter": 800.25, "description": "Rent", "assetSymbol": null, "createdAt": "..." } ],
  "page": 0, "size": 20, "totalElements": 2, "totalPages": 1
}
```

### `POST /accounts/{id}/orders`

Request:
```json
{ "symbol": "PETR4", "type": "BUY", "quantity": 10 }
```
`type` is `BUY` or `SELL`; `quantity` is a whole number from 1 to 1,000,000. The order executes immediately at the asset's current price.

Response `201`:
```json
{
  "id": 1, "symbol": "PETR4", "type": "BUY", "quantity": 10,
  "unitPrice": 35.00, "total": 350.00, "realizedProfit": null,
  "balanceAfter": 9650.00, "createdAt": "2026-10-16T14:10:00Z"
}
```
`realizedProfit` is filled only on `SELL`. Errors: `404 ASSET_NOT_FOUND`, `422 INSUFFICIENT_FUNDS` (buy), `422 INSUFFICIENT_POSITION` (sell more than owned), `400` for a bad body.

### `GET /accounts/{id}/portfolio`

Response `200`:
```json
{
  "accountId": 1,
  "cashBalance": 9650.00,
  "investedCost": 350.00,
  "marketValue": 400.00,
  "totalEquity": 10050.00,
  "profitLoss": 50.00,
  "profitLossPercent": 14.29,
  "positions": [
    {
      "symbol": "PETR4", "name": "Petroleo Brasileiro S.A.", "quantity": 10,
      "averagePrice": 35.0000, "currentPrice": 40.00,
      "cost": 350.00, "marketValue": 400.00,
      "profitLoss": 50.00, "profitLossPercent": 14.29
    }
  ]
}
```

### `GET /assets?search=` and `GET /assets/{symbol}`

Response `200`: `{ "id": 1, "symbol": "PETR4", "name": "...", "price": 35.00, "updatedAt": "..." }` (or a list). Symbols are case-insensitive. Error: `404 ASSET_NOT_FOUND`.

### `POST /assets` (ADMIN)

Request: `{ "symbol": "ABEV3", "name": "Ambev S.A.", "price": 14.50 }`. Response `201` (the asset). Errors: `403 ACCESS_DENIED` for a `USER`, `409 ASSET_ALREADY_EXISTS`.

### `PUT /assets/{symbol}/price` (ADMIN)

Request: `{ "price": 15.00 }`. Response `200` (the asset).

## Errors

Every error is an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem document with an extra stable `code`:

```json
{ "type": "about:blank", "title": "Bad Request", "status": 400, "detail": "Request validation failed",
  "code": "VALIDATION_ERROR", "errors": { "password": "must have 8 to 64 characters, ..." } }
```

| Status | `code`                                                                                  |
| ------ | --------------------------------------------------------------------------------------- |
| 400    | `VALIDATION_ERROR`, `MALFORMED_REQUEST`, `INVALID_PARAMETER`                             |
| 401    | `UNAUTHORIZED` (no or invalid token), `INVALID_CREDENTIALS` (login)                      |
| 403    | `ACCESS_DENIED`                                                                         |
| 404    | `ACCOUNT_NOT_FOUND`, `ASSET_NOT_FOUND`, `USER_NOT_FOUND`                                |
| 409    | `EMAIL_ALREADY_REGISTERED`, `ASSET_ALREADY_EXISTS`                                      |
| 422    | `INSUFFICIENT_FUNDS`, `INSUFFICIENT_POSITION`, `INVALID_AMOUNT`                         |
| 500    | `INTERNAL_ERROR` (details only go to the server log)                                    |

## Decisions and trade-offs

- **404 instead of 403 for other people's data**: a `403` would confirm that the account exists.
- **Pessimistic lock** (`FOR UPDATE`) instead of optimistic versioning: money movements on one account are short and conflicts are plausible, so waiting is simpler than retrying.
- **Whole-number quantities**: fractional shares would complicate the average price for no learning value here.
- **JWT without refresh token**: kept small on purpose; the next step would be short-lived access tokens plus refresh tokens.
- **H2 in tests, PostgreSQL in production**: tests run anywhere without Docker. The Docker smoke test in CI covers the real database and the Flyway migrations.
