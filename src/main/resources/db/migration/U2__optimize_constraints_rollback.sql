-- =====================================================================
-- U2__optimize_constraints_rollback.sql
-- 作用：撤销 V2__optimize_constraints.sql 的全部变更
-- 执行：mysql -uroot -p land_check < U2__optimize_constraints_rollback.sql
-- 说明：仅在 V2 执行失败或需要回退时使用；执行前同样建议备份。
-- =====================================================================

SET NAMES utf8mb4;

-- 2. 撤销索引（顺序与 V2 相反）
ALTER TABLE `plot_change`
  DROP INDEX `idx_operator`;

ALTER TABLE `area_check_batch`
  DROP INDEX `idx_importer`;

ALTER TABLE `sys_log`
  DROP INDEX `idx_module`;

ALTER TABLE `notice`
  DROP INDEX `idx_status_publish`;

ALTER TABLE `verify_record`
  DROP INDEX `idx_verify_date`,
  DROP INDEX `idx_inspector`;

ALTER TABLE `feedback_ticket`
  DROP INDEX `idx_status`,
  DROP INDEX `idx_handler`;

ALTER TABLE `verify_task`
  DROP INDEX `idx_status`;

ALTER TABLE `plot`
  DROP INDEX `idx_region`,
  DROP INDEX `idx_deleted_status`;

-- 1. 撤销唯一约束，恢复普通索引
ALTER TABLE `inspector`
  DROP INDEX `uk_inspector_user`,
  ADD INDEX `idx_user` (`user_id`);

ALTER TABLE `farmer`
  DROP INDEX `uk_farmer_user`,
  ADD INDEX `idx_user` (`user_id`);
