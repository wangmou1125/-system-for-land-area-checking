-- =====================================================================
-- V2__optimize_constraints.sql
-- 作用：为 land_check 库补充一对一唯一约束与高频查询索引
-- 适用：已经存在的数据库；全新安装请直接执行 ../schema.sql（已包含本脚本内容）
-- 执行：mysql -uroot -p land_check < V2__optimize_constraints.sql
-- 回滚：执行同目录 U2__optimize_constraints_rollback.sql
-- =====================================================================
--
-- 执行前务必：
--   1. 备份：mysqldump -uroot -p --databases land_check > backup_before_v2.sql
--   2. 确认下面的检查 SQL 全部返回 0 行（存在重复时先清理，否则唯一键会创建失败）
--
-- SELECT user_id, COUNT(*) c FROM farmer    WHERE user_id IS NOT NULL GROUP BY user_id HAVING c > 1;
-- SELECT user_id, COUNT(*) c FROM inspector WHERE user_id IS NOT NULL GROUP BY user_id HAVING c > 1;
--
-- 注意：MySQL 的 DDL 会隐式提交，若中途失败，已执行的语句不会自动回滚，
--       请使用 U2 脚本按相反顺序撤销，或从备份恢复。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 账号与农户/核查员档案的一对一唯一约束
--    原来的普通索引 idx_user 由唯一索引替代，避免同一账号挂多条档案
-- ---------------------------------------------------------------------
ALTER TABLE `farmer`
  ADD UNIQUE KEY `uk_farmer_user` (`user_id`),
  DROP INDEX `idx_user`;

ALTER TABLE `inspector`
  ADD UNIQUE KEY `uk_inspector_user` (`user_id`),
  DROP INDEX `idx_user`;

-- ---------------------------------------------------------------------
-- 2. 高频查询索引
-- ---------------------------------------------------------------------

-- 地块：按区划统计、按删除标记 + 面积状态筛选
ALTER TABLE `plot`
  ADD INDEX `idx_region` (`region_id`),
  ADD INDEX `idx_deleted_status` (`is_deleted`, `area_status`);

-- 核查任务：按状态筛选
ALTER TABLE `verify_task`
  ADD INDEX `idx_status` (`status`);

-- 异议工单：按状态筛选、按处理人查询
ALTER TABLE `feedback_ticket`
  ADD INDEX `idx_status` (`status`),
  ADD INDEX `idx_handler` (`handler_id`);

-- 核查记录：近 6 个月趋势统计、按核查员查询
ALTER TABLE `verify_record`
  ADD INDEX `idx_verify_date` (`verify_date`),
  ADD INDEX `idx_inspector` (`inspector_id`);

-- 公告：登录页取最新已发布公告
ALTER TABLE `notice`
  ADD INDEX `idx_status_publish` (`status`, `publish_time`);

-- 操作日志：按模块筛选
ALTER TABLE `sys_log`
  ADD INDEX `idx_module` (`module`);

-- 导入批次：按导入人查询
ALTER TABLE `area_check_batch`
  ADD INDEX `idx_importer` (`importer_id`);

-- 变更留痕：按操作人查询
ALTER TABLE `plot_change`
  ADD INDEX `idx_operator` (`operator_id`);
