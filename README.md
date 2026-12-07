# Financial API

[![CI](https://github.com/KlebersonDuarte/financial-api/actions/workflows/ci.yml/badge.svg)](https://github.com/KlebersonDuarte/financial-api/actions/workflows/ci.yml)

A REST API for a **simulated financial wallet**, built with **Java 21 and Spring Boot**. Users register, open accounts, deposit and withdraw money, and buy and sell fictional assets, with a portfolio that shows average price, market value and profit or loss. No real money is involved.

It focuses on what makes a backend trustworthy: authentication and authorization, money handled with `BigDecimal`, database transactions, concurrency safety, validation and consistent errors.

## Features

- **Authentication**: registration with BCrypt passwords, login that returns a **JWT**, `USER` and `ADMIN` roles
- **Accounts**: several per user, strictly private (nobody can see or touch someone else's account)
- **Deposits and withdrawals** with an auditable statement (balance after every movement), filtering and pagination
- **Investments**: buy and sell assets at the current price; **weighted average price**, realized profit on sales
- **Portfolio**: positions, market value, unrealized profit/loss and percentage, total equity
- **Assets** managed by admins (price updates simulate the market)
- Consistent error format (RFC 9457 problem details) with stable error codes
- Interactive documentation (Swagger UI), Docker, automated tests and CI/CD

## Stack

| Area            | Technology                                                    |
| --------------- | ------------------------------------------------------------- |
| Language        | Java 21                                                       |
| Framework       | Spring Boot 3.5 (Web, Data JPA, Security, Validation)         |
| Database        | PostgreSQL 16, schema managed by Flyway migrations            |
| Auth            | Spring Security + JWT ([jjwt](https://github.com/jwtk/jjwt)), BCrypt |
| Docs            | springdoc-openapi (Swagger UI)                                |
| Tests           | JUnit 5, Mockito, AssertJ, MockMvc, H2                        |
| DevOps          | Docker, Docker Compose, GitHub Actions                        |

## Quick start

### With Docker (everything)

```bash
git clone https://github.com/KlebersonDuarte/financial-api.git
cd financial-api

cp .env.example .env        # PowerShell: Copy-Item .env.example .env
# open .env and fill in DB_PASSWORD and JWT_SECRET
docker compose up --build
```

| URL                                       | What                          |
| ----------------------------------------- | ----------------------------- |
| http://localhost:8080/swagger-ui.html     | Interactive documentation     |
| http://localhost:8080/api/v1/health       | Health check                  |

Generate a `JWT_SECRET` (at least 32 characters) with `openssl rand -hex 32` or `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"`.

### From IntelliJ / the terminal (database in Docker)

Requires JDK 21. Maven itself is optional: the repository ships the Maven Wrapper (`./mvnw`, or `mvnw.cmd` on Windows), which downloads the right Maven version on first use.

```bash
docker compose up -d db          # PostgreSQL on localhost:5433
```

Run `FinancialApiApplication` with these environment variables (IntelliJ: *Run > Edit Configurations > Environment variables*):

```text
DB_URL=jdbc:postgresql://localhost:5433/financial_api
DB_USERNAME=financial
DB_PASSWORD=<the DB_PASSWORD from your .env>
JWT_SECRET=<at least 32 characters>
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=Admin1234
```

or from the terminal: `./mvnw spring-boot:run` with the same variables exported.

Spring does not read `.env` files by itself: with Docker Compose the `.env` is read by Compose, and when you run from the IDE you set the variables as above.

## Try it

```bash
# 1. Register and log in
curl -X POST localhost:8080/api/v1/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Ana Lima","email":"ana@example.com","password":"Senha1234"}'

TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login -H "Content-Type: application/json" \
  -d '{"email":"ana@example.com","password":"Senha1234"}' | jq -r .accessToken)

# 2. Open an account and deposit
curl -X POST localhost:8080/api/v1/accounts -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"name":"Main account"}'
curl -X POST localhost:8080/api/v1/accounts/1/deposits -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"amount": 10000.00}'

# 3. Buy 10 shares of a seeded asset and look at the portfolio
curl -X POST localhost:8080/api/v1/accounts/1/orders -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"symbol":"PETR4","type":"BUY","quantity":10}'
curl localhost:8080/api/v1/accounts/1/portfolio -H "Authorization: Bearer $TOKEN"
```

Five fictional assets are created by the migrations: `PETR4`, `VALE3`, `ITUB4`, `BBAS3`, `WEGE3`. Anyone who registers is a `USER`; the first `ADMIN` is created at startup from `ADMIN_EMAIL` and `ADMIN_PASSWORD`.

## API

All routes are under `/api/v1`. Everything except `health` and `auth/*` needs `Authorization: Bearer <token>`. Full request and response examples for every endpoint are in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md#endpoint-reference).

| Method | Route                                  | Who    | Description                               |
| ------ | -------------------------------------- | ------ | ----------------------------------------- |
| GET    | `/health`                              | public | Liveness check                            |
| POST   | `/auth/register`                       | public | Create a user                             |
| POST   | `/auth/login`                          | public | Get a JWT                                 |
| GET    | `/users/me`                            | user   | The authenticated user                    |
| POST   | `/accounts`                            | user   | Open an account                           |
| GET    | `/accounts`                            | user   | List my accounts                          |
| GET    | `/accounts/{id}`                       | user   | One of my accounts                        |
| POST   | `/accounts/{id}/deposits`              | user   | Deposit                                   |
| POST   | `/accounts/{id}/withdrawals`           | user   | Withdraw                                  |
| GET    | `/accounts/{id}/transactions`          | user   | Statement (`type`, `page`, `size`)        |
| POST   | `/accounts/{id}/orders`                | user   | Buy or sell an asset                      |
| GET    | `/accounts/{id}/portfolio`             | user   | Positions, profit/loss, total equity      |
| GET    | `/assets`                              | user   | List assets (`search`)                    |
| GET    | `/assets/{symbol}`                     | user   | One asset                                 |
| POST   | `/assets`                              | ADMIN  | Create an asset                           |
| PUT    | `/assets/{symbol}/price`               | ADMIN  | Change an asset's price                   |

Errors always look like this, with a stable `code`:

```json
{
  "type": "about:blank",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "Insufficient funds: balance is 100.00, requested 100.01",
  "code": "INSUFFICIENT_FUNDS"
}
```

## Design highlights

- **Money is `BigDecimal`**, never `double`. Totals use 2 decimal places and the average price 4.
- **Transactions**: an order saves the cash movement, the position, the order and the statement line **together or not at all**.
- **Concurrency**: the account row is locked (`SELECT ... FOR UPDATE`) while money moves, so two simultaneous withdrawals cannot spend the same balance twice. The database also refuses a negative balance (`CHECK (balance >= 0)`) as a last line of defence.
- **Privacy by design**: queries search by account id *and* owner id, so someone else's account answers `404`, not `403`. The user always comes from the token, never from the request.
- **Layers**: controllers (HTTP) → services (rules) → repositories (database). Entities never leave the API; DTOs (records) define what goes in and out.
- **Migrations, not auto-DDL**: Flyway owns the schema; Hibernate only reads and writes.
- **Login does not reveal** whether an email exists (same error and same timing for both failures).

More in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## Project structure

```text
src/main/java/com/example/financial_api/
├── FinancialApiApplication.java
├── user/          # User, Role, registration and login
├── account/       # Account, deposits, withdrawals, statement
├── transaction/   # Transaction (statement line) and its repository
├── asset/         # Asset and its administration
├── investment/    # Orders, positions, portfolio, PortfolioMath
├── security/      # JWT service and filter, access rules (SecurityConfig)
├── exception/     # Business exceptions and the global error handler
├── config/        # OpenAPI setup, admin seeding
├── common/        # PageResponse
└── health/        # GET /health
src/main/resources/
├── application.yml
└── db/migration/  # V1 schema, V2 sample assets
src/test/          # unit tests (math, entity, service) and integration tests
```

## Tests

```bash
./mvnw verify
```

- **Unit tests**: `PortfolioMath` (pure arithmetic), `Account` (balance rules), `InvestmentService` (with Mockito).
- **Integration tests**: the whole application against an in-memory H2 database, through HTTP requests: registration and login, authorization (`401`, `403`, `404` for other users' data), deposits and withdrawals, the statement, and the full investment journey with every business rule.

They need no Docker and no database. CI also runs a smoke test against the real PostgreSQL stack (`scripts/smoke-test.sh`).

## CI/CD

| Workflow                                       | Trigger            | What it does                                                                     |
| ---------------------------------------------- | ------------------ | -------------------------------------------------------------------------------- |
| [`ci.yml`](.github/workflows/ci.yml)           | push, pull request | `./mvnw verify`, then builds the Docker stack and runs the smoke test on PostgreSQL |
| [`release.yml`](.github/workflows/release.yml) | tag `v*`           | Runs CI, publishes the image to GitHub Container Registry, creates a Release     |

## Configuration

| Variable                 | Default                                           | Description                                              |
| ------------------------ | ------------------------------------------------- | -------------------------------------------------------- |
| `DB_URL`                 | `jdbc:postgresql://localhost:5432/financial_api`  | JDBC URL                                                 |
| `DB_USERNAME`            | `postgres`                                        | Database user                                            |
| `DB_PASSWORD`            | *(empty)*                                         | Database password                                        |
| `JWT_SECRET`             | **required**, 32+ characters                      | Secret that signs the tokens                             |
| `JWT_EXPIRATION_MINUTES` | `60`                                              | Token lifetime                                           |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | *(empty)*                                 | When both are set, an ADMIN is created on startup        |
| `CORS_ALLOWED_ORIGINS`   | `http://localhost:5173,http://localhost:3000`     | Browsers allowed to call the API                         |
| `PORT`                   | `8080`                                            | HTTP port                                                |

## Limitations and next steps

- Orders are always market orders executed immediately at the current price; limit orders would need a background job.
- Asset prices are changed by an admin, not by a real quote feed.
- No refresh tokens or password reset yet.
- Possible additions: idempotency keys for deposits, Redis cache for assets, Testcontainers for PostgreSQL in the integration tests.
