-- V8: source data of spec "Điểm Tựa XNK" section 4 (GĐ1c, ADR-0009).
-- New, empty tables only; no rewrite of existing data. Amounts in foreign currency NUMERIC(19,2), rates NUMERIC(19,6).

-- khach_hang: corporate customer, scoped to a branch (ma_cn); primary RM = người phụ trách chính (does not limit access).
CREATE TABLE customer (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cif                    VARCHAR(30)   NOT NULL,
    name                   VARCHAR(200)  NOT NULL,
    segment                VARCHAR(20)   NOT NULL,
    branch_id              BIGINT        NOT NULL REFERENCES branch (id) ON DELETE RESTRICT,
    primary_rm_id          BIGINT        REFERENCES app_user (id) ON DELETE SET NULL,
    main_revenue_currency  VARCHAR(3)    NOT NULL,
    usd_loan_eligible      BOOLEAN       NOT NULL,
    derivative_limit_usd   NUMERIC(19,2) NOT NULL,
    fx_loan_limit_usd      NUMERIC(19,2),
    created_time           TIMESTAMPTZ   NOT NULL,
    created_by             VARCHAR(50)   NOT NULL,
    modified_time          TIMESTAMPTZ   NOT NULL,
    modified_by            VARCHAR(50)   NOT NULL,
    version                BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_customer_cif UNIQUE (cif),
    CONSTRAINT ck_customer_currency CHECK (main_revenue_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_customer_limits CHECK (derivative_limit_usd >= 0 AND (fx_loan_limit_usd IS NULL OR fx_loan_limit_usd >= 0))
);
-- Branch-scoped lists (RM / LD_CN see only their branch).
CREATE INDEX ix_customer_branch ON customer (branch_id);

-- nghia_vu_tttm: L/C, UPAS, D/P, D/A, TTr, contracts.
CREATE TABLE trade_obligation (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code                 VARCHAR(40)   NOT NULL,
    customer_id          BIGINT        NOT NULL REFERENCES customer (id) ON DELETE CASCADE,
    type                 VARCHAR(10)   NOT NULL,
    direction            VARCHAR(10)   NOT NULL,
    currency             VARCHAR(3)    NOT NULL,
    amount               NUMERIC(19,2) NOT NULL,
    issue_date           DATE          NOT NULL,
    payment_date         DATE          NOT NULL,
    upas_rate_pct        NUMERIC(9,4),
    financed_days        INTEGER,
    linked_contract      VARCHAR(40),
    counterparty         VARCHAR(200),
    issue_rate           NUMERIC(19,6),
    issue_forward_rate   NUMERIC(19,6),
    plan_rate            NUMERIC(19,6),
    created_time         TIMESTAMPTZ   NOT NULL,
    created_by           VARCHAR(50)   NOT NULL,
    modified_time        TIMESTAMPTZ   NOT NULL,
    modified_by          VARCHAR(50)   NOT NULL,
    version              BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_trade_obligation_code UNIQUE (code),
    CONSTRAINT ck_trade_obligation_type CHECK (type IN ('UPAS', 'IL', 'ELC', 'DP', 'DA', 'TTR', 'HD')),
    CONSTRAINT ck_trade_obligation_direction CHECK (direction IN ('PAY', 'RECEIVE')),
    CONSTRAINT ck_trade_obligation_currency CHECK (currency ~ '^[A-Z]{3}$' AND currency <> 'VND'),
    CONSTRAINT ck_trade_obligation_amount CHECK (amount > 0),
    CONSTRAINT ck_trade_obligation_dates CHECK (payment_date >= issue_date),
    CONSTRAINT ck_trade_obligation_upas CHECK (type <> 'UPAS' OR (upas_rate_pct IS NOT NULL AND upas_rate_pct >= 0
        AND financed_days IS NOT NULL AND financed_days > 0)),
    CONSTRAINT ck_trade_obligation_rates CHECK ((issue_rate IS NULL OR issue_rate > 0)
        AND (issue_forward_rate IS NULL OR issue_forward_rate > 0) AND (plan_rate IS NULL OR plan_rate > 0))
);
CREATE INDEX ix_trade_obligation_customer ON trade_obligation (customer_id, payment_date);

-- nhu_cau_du_kien: recurring needs without documents yet.
CREATE TABLE forecast_need (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code               VARCHAR(40)   NOT NULL,
    customer_id        BIGINT        NOT NULL REFERENCES customer (id) ON DELETE CASCADE,
    direction          VARCHAR(10)   NOT NULL,
    currency           VARCHAR(3)    NOT NULL,
    amount_per_period  NUMERIC(19,2) NOT NULL,
    payment_day        INTEGER       NOT NULL,
    start_month        DATE          NOT NULL,
    periods            INTEGER       NOT NULL,
    frequency_months   INTEGER       NOT NULL,
    certainty_pct      NUMERIC(5,2)  NOT NULL,
    description        VARCHAR(500),
    declared_date      DATE,
    CONSTRAINT uq_forecast_need_code UNIQUE (code),
    CONSTRAINT ck_forecast_need_direction CHECK (direction IN ('PAY', 'RECEIVE')),
    CONSTRAINT ck_forecast_need_currency CHECK (currency ~ '^[A-Z]{3}$' AND currency <> 'VND'),
    CONSTRAINT ck_forecast_need_values CHECK (amount_per_period > 0 AND payment_day BETWEEN 1 AND 31 AND periods > 0
        AND frequency_months BETWEEN 1 AND 12 AND certainty_pct BETWEEN 0 AND 100
        AND start_month = date_trunc('month', start_month)::date)
);
CREATE INDEX ix_forecast_need_customer ON forecast_need (customer_id);

-- khoan_vay: loan contracts (source of CCS suggestions R7 / R8).
CREATE TABLE loan (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contract_code            VARCHAR(40)   NOT NULL,
    customer_id              BIGINT        NOT NULL REFERENCES customer (id) ON DELETE CASCADE,
    currency                 VARCHAR(3)    NOT NULL,
    outstanding              NUMERIC(19,2) NOT NULL,
    rate_pct                 NUMERIC(9,4)  NOT NULL,
    day_basis                INTEGER       NOT NULL,
    disbursement_date        DATE          NOT NULL,
    maturity_date            DATE          NOT NULL,
    interest_period_months   INTEGER       NOT NULL,
    principal_mode           VARCHAR(20)   NOT NULL,
    created_time             TIMESTAMPTZ   NOT NULL,
    created_by               VARCHAR(50)   NOT NULL,
    modified_time            TIMESTAMPTZ   NOT NULL,
    modified_by              VARCHAR(50)   NOT NULL,
    version                  BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_loan_contract UNIQUE (contract_code),
    CONSTRAINT ck_loan_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_loan_values CHECK (outstanding > 0 AND rate_pct >= 0 AND day_basis IN (360, 365)
        AND maturity_date > disbursement_date AND interest_period_months BETWEEN 1 AND 12),
    CONSTRAINT ck_loan_principal CHECK (principal_mode IN ('BULLET', 'AMORTIZING'))
);
CREATE INDEX ix_loan_customer ON loan (customer_id);

-- giao_dich: closed forwards / CCS / spot linked to an obligation by its code (ref_chung_tu, no FK: may be historic).
CREATE TABLE fx_deal (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    deal_no          VARCHAR(40)   NOT NULL,
    customer_id      BIGINT        NOT NULL REFERENCES customer (id) ON DELETE CASCADE,
    product          VARCHAR(10)   NOT NULL,
    customer_side    VARCHAR(10)   NOT NULL,
    currency         VARCHAR(3)    NOT NULL,
    amount           NUMERIC(19,2) NOT NULL,
    rate             NUMERIC(19,6),
    trade_date       DATE          NOT NULL,
    value_date       DATE          NOT NULL,
    obligation_ref   VARCHAR(40),
    proposal_ref     VARCHAR(40),
    CONSTRAINT uq_fx_deal_no UNIQUE (deal_no),
    CONSTRAINT ck_fx_deal_product CHECK (product IN ('FORWARD', 'CCS', 'SPOT')),
    CONSTRAINT ck_fx_deal_side CHECK (customer_side IN ('BUY', 'SELL')),
    CONSTRAINT ck_fx_deal_values CHECK (currency ~ '^[A-Z]{3}$' AND amount > 0 AND (rate IS NULL OR rate > 0)
        AND value_date >= trade_date)
);
-- Hedged amount per obligation (sum of deals with ref = code).
CREATE INDEX ix_fx_deal_obligation_ref ON fx_deal (obligation_ref);
CREATE INDEX ix_fx_deal_customer ON fx_deal (customer_id);

-- lich_su_fx: monthly FX volume / profit per customer (NIM bình quân).
CREATE TABLE fx_history (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    year          INTEGER       NOT NULL,
    month         INTEGER       NOT NULL,
    customer_id   BIGINT        NOT NULL REFERENCES customer (id) ON DELETE CASCADE,
    direction     VARCHAR(10)   NOT NULL,
    deal_type     VARCHAR(10)   NOT NULL,
    volume_usd    NUMERIC(19,2) NOT NULL,
    profit_vnd    NUMERIC(19,0) NOT NULL,
    CONSTRAINT uq_fx_history UNIQUE (customer_id, year, month, direction, deal_type),
    CONSTRAINT ck_fx_history_values CHECK (year BETWEEN 2000 AND 2100 AND month BETWEEN 1 AND 12 AND volume_usd >= 0
        AND direction IN ('BUY', 'SELL') AND deal_type IN ('SPOT', 'FORWARD'))
);

-- chinh_sach: per-customer hedge ratios (default 30 / 60 / 90 when absent).
CREATE TABLE hedge_policy (
    customer_id   BIGINT       PRIMARY KEY REFERENCES customer (id) ON DELETE CASCADE,
    pct_180       NUMERIC(5,2) NOT NULL,
    pct_90        NUMERIC(5,2) NOT NULL,
    pct_30        NUMERIC(5,2) NOT NULL,
    plan_rate     NUMERIC(19,6),
    CONSTRAINT ck_hedge_policy_values CHECK (pct_180 BETWEEN 0 AND 100 AND pct_90 BETWEEN 0 AND 100
        AND pct_30 BETWEEN 0 AND 100 AND (plan_rate IS NULL OR plan_rate > 0))
);

-- lich_su_ty_gia / lich_su_ty_gia_eur: listed website rates per day, used only to look up S₀.
CREATE TABLE listed_rate (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    currency     VARCHAR(3)    NOT NULL,
    rate_date    DATE          NOT NULL,
    bank_buy     NUMERIC(19,6) NOT NULL,
    bank_sell    NUMERIC(19,6) NOT NULL,
    source       VARCHAR(100),
    CONSTRAINT uq_listed_rate UNIQUE (currency, rate_date),
    CONSTRAINT ck_listed_rate_values CHECK (currency ~ '^[A-Z]{3}$' AND currency <> 'VND' AND bank_buy > 0
        AND bank_sell >= bank_buy)
);

-- ngay_nghi: VN and US market holidays (spot date calculation).
CREATE TABLE market_holiday (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    holiday_date  DATE         NOT NULL,
    market        VARCHAR(2)   NOT NULL,
    note          VARCHAR(200),
    CONSTRAINT uq_market_holiday UNIQUE (holiday_date, market),
    CONSTRAINT ck_market_holiday_market CHECK (market IN ('VN', 'US'))
);

-- Branch users see their branch's customers by default; managing / importing stays with head office.
INSERT INTO role_permission (role, permission) VALUES ('RM', 'CUSTOMER_VIEW'), ('LD_CN', 'CUSTOMER_VIEW');
