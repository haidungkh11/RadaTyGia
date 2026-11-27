-- V2: user accounts (roles TSC / CN / KH) and refresh tokens for JWT authentication.

CREATE TABLE app_user (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username       VARCHAR(50)  NOT NULL,
    email          VARCHAR(254) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    role           VARCHAR(10)  NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_app_user_username UNIQUE (username),
    CONSTRAINT uq_app_user_email UNIQUE (email),
    -- Usernames and emails are stored normalized to lower case by the application.
    CONSTRAINT ck_app_user_username CHECK (username ~ '^[a-z0-9._-]{3,50}$'),
    CONSTRAINT ck_app_user_email_lower CHECK (email = lower(email)),
    -- TSC = Trụ sở chính (head office), CN = Chi nhánh (branch), KH = Khách hàng (customer).
    CONSTRAINT ck_app_user_role CHECK (role IN ('TSC', 'CN', 'KH')),
    CONSTRAINT ck_app_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE refresh_token (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    -- SHA-256 hex of the opaque token; the raw token is never stored.
    token_hash  VARCHAR(64) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_token_expiry CHECK (expires_at > created_at)
);

-- Supports revoking all tokens of a user (logout everywhere / role change).
CREATE INDEX ix_refresh_token_user_id ON refresh_token (user_id);
