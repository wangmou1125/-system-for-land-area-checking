-- =====================================================================
-- U4__add_login_security_rollback.sql
-- 作用：撤销 V4 增加的登录安全字段
-- =====================================================================

SET NAMES utf8mb4;

ALTER TABLE `sys_user`
  DROP COLUMN `token_version`,
  DROP COLUMN `locked_until`,
  DROP COLUMN `failed_attempts`;
