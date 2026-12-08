-- =====================================================================
-- V4__add_login_security.sql
-- 作用：登录失败锁定与令牌版本（登出/改密后旧令牌失效）
-- 执行：mysql -uroot -p land_check < V4__add_login_security.sql
-- 回滚：执行 U4__add_login_security_rollback.sql
-- =====================================================================

SET NAMES utf8mb4;

ALTER TABLE `sys_user`
  ADD COLUMN `failed_attempts` int NOT NULL DEFAULT '0' COMMENT '连续登录失败次数',
  ADD COLUMN `locked_until` datetime DEFAULT NULL COMMENT '锁定截止时间',
  ADD COLUMN `token_version` int NOT NULL DEFAULT '0' COMMENT '令牌版本，改密/登出递增';
