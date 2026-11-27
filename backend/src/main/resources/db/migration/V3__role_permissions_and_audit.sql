-- V3: configurable role → permission matrix and audit trail for administrative actions.

-- Permissions granted to the configurable roles. TSC is NOT stored: it implicitly has every permission and cannot
-- be edited (prevents locking the head office out). Permission codes are defined by the application enum
-- vn.radartygia.permission.entity.Permission; unknown codes are ignored when loading.
CREATE TABLE role_permission (
    role        VARCHAR(10) NOT NULL,
    permission  VARCHAR(50) NOT NULL,
    CONSTRAINT pk_role_permission PRIMARY KEY (role, permission),
    CONSTRAINT ck_role_permission_role CHECK (role IN ('CN', 'KH'))
);

-- Defaults: CN and KH can use the end-user features; user administration stays with TSC.
INSERT INTO role_permission (role, permission) VALUES
    ('CN', 'DASHBOARD_VIEW'), ('CN', 'HISTORY_VIEW'), ('CN', 'ALERT_MANAGE'),
    ('KH', 'DASHBOARD_VIEW'), ('KH', 'HISTORY_VIEW'), ('KH', 'ALERT_MANAGE');

CREATE TABLE audit_event (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at     TIMESTAMPTZ  NOT NULL,
    -- Kept as text so the trail survives if the actor account is removed later.
    actor_username  VARCHAR(50)  NOT NULL,
    action          VARCHAR(50)  NOT NULL,
    target_type     VARCHAR(30),
    target_id       VARCHAR(64),
    target_label    VARCHAR(100),
    -- Short, safe summary (never passwords, tokens or other secrets).
    details         VARCHAR(1000),
    correlation_id  VARCHAR(64)
);

-- The audit screen lists newest first and filters by action.
CREATE INDEX ix_audit_event_occurred_at ON audit_event (occurred_at DESC);
CREATE INDEX ix_audit_event_action ON audit_event (action, occurred_at DESC);
