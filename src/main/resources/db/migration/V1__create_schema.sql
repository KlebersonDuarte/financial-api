-- Schema of the Financial API (PostgreSQL). Flyway runs this file once, in order.
-- NEVER edit a migration that already ran: add V3, V4... instead.

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL
);

CREATE TABLE accounts (
    id         BIGSERIAL PRIMARY KEY,
    owner_id   BIGINT        NOT NULL REFERENCES users (id),
    name       VARCHAR(100)  NOT NULL,
    -- The database itself refuses a negative balance, even if the code had a bug
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
    created_at TIMESTAMPTZ   NOT NULL
);
CREATE INDEX idx_accounts_owner ON accounts (owner_id);

CREATE TABLE assets (
    id         BIGSERIAL PRIMARY KEY,
    symbol     VARCHAR(20)    NOT NULL UNIQUE,
    name       VARCHAR(100)   NOT NULL,
    price      NUMERIC(19, 2) NOT NULL CHECK (price > 0),
    updated_at TIMESTAMPTZ    NOT NULL
);

CREATE TABLE transactions (
    id            BIGSERIAL PRIMARY KEY,
    account_id    BIGINT         NOT NULL REFERENCES accounts (id),
    type          VARCHAR(20)    NOT NULL,
    amount        NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    balance_after NUMERIC(19, 2) NOT NULL,
    description   VARCHAR(200),
    asset_symbol  VARCHAR(20),
    created_at    TIMESTAMPTZ    NOT NULL
);
CREATE INDEX idx_transactions_account_created ON transactions (account_id, created_at DESC);

CREATE TABLE positions (
    id            BIGSERIAL PRIMARY KEY,
    account_id    BIGINT         NOT NULL REFERENCES accounts (id),
    asset_id      BIGINT         NOT NULL REFERENCES assets (id),
    quantity      BIGINT         NOT NULL CHECK (quantity > 0),
    average_price NUMERIC(19, 4) NOT NULL,
    UNIQUE (account_id, asset_id)
);

CREATE TABLE orders (
    id              BIGSERIAL PRIMARY KEY,
    account_id      BIGINT         NOT NULL REFERENCES accounts (id),
    asset_id        BIGINT         NOT NULL REFERENCES assets (id),
    type            VARCHAR(20)    NOT NULL,
    quantity        BIGINT         NOT NULL CHECK (quantity > 0),
    unit_price      NUMERIC(19, 2) NOT NULL,
    total           NUMERIC(19, 2) NOT NULL,
    realized_profit NUMERIC(19, 2),
    created_at      TIMESTAMPTZ    NOT NULL
);
CREATE INDEX idx_orders_account ON orders (account_id);
