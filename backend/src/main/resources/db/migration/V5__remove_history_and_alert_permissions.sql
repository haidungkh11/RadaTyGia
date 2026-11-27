-- V5: "Lịch sử tỷ giá" and "Cảnh báo" features were removed (user request 2026-11-25).
-- Drop their permission grants; the codes no longer exist in the application enum.
DELETE FROM role_permission WHERE permission IN ('HISTORY_VIEW', 'ALERT_MANAGE');
