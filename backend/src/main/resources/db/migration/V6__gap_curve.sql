-- V6: đường cong gap lãi suất (USD/VND interest-rate gap curve), versioned by session.
-- Every "Cập nhật" inserts a new version; the effective one is the latest by (data_date, id).

CREATE TABLE gap_curve_version (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    base_currency   VARCHAR(3)     NOT NULL DEFAULT 'USD',
    quote_currency  VARCHAR(3)     NOT NULL DEFAULT 'VND',
    data_date       DATE           NOT NULL,
    -- Spot used to convert gap (%/year) <-> points (VND): points = spot * gap/100 * days/365.
    spot_buy        NUMERIC(19, 6) NOT NULL,
    spot_sell       NUMERIC(19, 6) NOT NULL,
    created_time    TIMESTAMPTZ    NOT NULL,
    created_by      VARCHAR(50)    NOT NULL,
    CONSTRAINT ck_gap_curve_pair CHECK (base_currency = 'USD' AND quote_currency = 'VND'),
    CONSTRAINT ck_gap_curve_spot CHECK (spot_buy > 0 AND spot_sell >= spot_buy)
);

-- Effective version lookup and history listing (newest first).
CREATE INDEX ix_gap_curve_version_effective ON gap_curve_version (data_date DESC, id DESC);

CREATE TABLE gap_curve_point (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id   BIGINT        NOT NULL REFERENCES gap_curve_version (id) ON DELETE CASCADE,
    tenor        VARCHAR(3)    NOT NULL,
    days         INTEGER       NOT NULL,
    sort_order   SMALLINT      NOT NULL,
    -- Gap in % per year (e.g. 1.7352 = 1.7352 %/năm), at most 4 decimals.
    gap_buy      NUMERIC(9, 4) NOT NULL,
    gap_sell     NUMERIC(9, 4) NOT NULL,
    -- Swap points in whole VND.
    point_buy    NUMERIC(15, 0) NOT NULL,
    point_sell   NUMERIC(15, 0) NOT NULL,
    -- Which value the user entered; the other was derived from spot.
    buy_basis    VARCHAR(5)    NOT NULL,
    sell_basis   VARCHAR(5)    NOT NULL,
    CONSTRAINT uq_gap_curve_point_tenor UNIQUE (version_id, tenor),
    CONSTRAINT ck_gap_curve_point_tenor CHECK (tenor IN ('ON', '1W', '2W', '3W', '1M', '2M', '3M', '6M', '9M', '1Y')),
    CONSTRAINT ck_gap_curve_point_days CHECK (days > 0),
    CONSTRAINT ck_gap_curve_point_basis CHECK (buy_basis IN ('GAP', 'POINT') AND sell_basis IN ('GAP', 'POINT'))
);

-- Defaults like the cost price table: CN may view; KH none; TSC implicitly all.
INSERT INTO role_permission (role, permission) VALUES ('CN', 'GAP_CURVE_VIEW');
