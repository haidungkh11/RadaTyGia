-- V7: five roles (ADR-0008) and the branch catalogue (chi_nhanh).
--   TSC  -> TSC_NHAP (head office maker; both TSC_* roles implicitly hold every permission)
--   CN   -> RM       (cán bộ KDNT chi nhánh)
--   new  LD_CN       (lãnh đạo chi nhánh, view only), TSC_DUYET (head office checker)
-- Small tables; the UPDATEs rewrite only a handful of rows.

CREATE TABLE branch (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- ma_cn, e.g. CN001. Stored upper case.
    code           VARCHAR(20)  NOT NULL,
    name           VARCHAR(150) NOT NULL,
    region         VARCHAR(10),
    status         VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE',
    created_time   TIMESTAMPTZ  NOT NULL,
    created_by     VARCHAR(50)  NOT NULL,
    modified_time  TIMESTAMPTZ  NOT NULL,
    modified_by    VARCHAR(50)  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_branch_code UNIQUE (code),
    CONSTRAINT ck_branch_code CHECK (code ~ '^[A-Z0-9_-]{2,20}$'),
    CONSTRAINT ck_branch_region CHECK (region IS NULL OR region IN ('BAC', 'TRUNG', 'NAM')),
    CONSTRAINT ck_branch_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

ALTER TABLE app_user DROP CONSTRAINT ck_app_user_role;
UPDATE app_user SET role = 'TSC_NHAP' WHERE role = 'TSC';
UPDATE app_user SET role = 'RM' WHERE role = 'CN';
ALTER TABLE app_user
    ADD CONSTRAINT ck_app_user_role CHECK (role IN ('TSC_NHAP', 'TSC_DUYET', 'RM', 'LD_CN', 'KH'));

-- Branch of RM / LD_CN users (required for those roles, enforced by the application because migrated RM rows have
-- no branch yet). RESTRICT: a branch in use cannot be deleted (the app only deactivates branches).
ALTER TABLE app_user ADD COLUMN branch_id BIGINT REFERENCES branch (id) ON DELETE RESTRICT;
CREATE INDEX ix_app_user_branch_id ON app_user (branch_id);

ALTER TABLE role_permission DROP CONSTRAINT ck_role_permission_role;
UPDATE role_permission SET role = 'RM' WHERE role = 'CN';
-- LD_CN starts with the same (view) grants RM has today.
INSERT INTO role_permission (role, permission)
SELECT 'LD_CN', permission FROM role_permission WHERE role = 'RM';
ALTER TABLE role_permission
    ADD CONSTRAINT ck_role_permission_role CHECK (role IN ('RM', 'LD_CN', 'KH'));
