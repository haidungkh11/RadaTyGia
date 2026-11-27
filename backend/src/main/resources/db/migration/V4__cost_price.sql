-- V4: bảng giá vốn (bank buy/sell cost prices per foreign currency per data date) + permissions.

CREATE TABLE cost_price (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Pair direction BASE/QUOTE: price = VND per 1 unit of base_currency.
    base_currency    VARCHAR(3)    NOT NULL,
    quote_currency   VARCHAR(3)    NOT NULL DEFAULT 'VND',
    -- Business date the prices apply to (calendar date, no time zone).
    data_date        DATE          NOT NULL,
    bank_buy_price   NUMERIC(19, 6) NOT NULL,
    bank_sell_price  NUMERIC(19, 6) NOT NULL,
    created_time     TIMESTAMPTZ   NOT NULL,
    created_by       VARCHAR(50)   NOT NULL,
    modified_time    TIMESTAMPTZ   NOT NULL,
    modified_by      VARCHAR(50)   NOT NULL,
    -- Optimistic locking for concurrent edits.
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_cost_price_base_currency CHECK (base_currency ~ '^[A-Z]{3}$' AND base_currency <> quote_currency),
    CONSTRAINT ck_cost_price_quote_currency CHECK (quote_currency = 'VND'),
    CONSTRAINT ck_cost_price_positive CHECK (bank_buy_price > 0 AND bank_sell_price > 0),
    CONSTRAINT ck_cost_price_spread CHECK (bank_sell_price >= bank_buy_price),
    -- One record per currency per data date (user decision 2026-11-25).
    CONSTRAINT uq_cost_price_pair_date UNIQUE (base_currency, quote_currency, data_date)
);

-- List screen: newest data date first, optionally filtered by date range.
CREATE INDEX ix_cost_price_data_date ON cost_price (data_date DESC);

-- Defaults: CN may view; KH has no access; TSC implicitly has everything.
INSERT INTO role_permission (role, permission) VALUES ('CN', 'COST_PRICE_VIEW');
