-- =====================================================================
-- V3__add_plot_center_index.sql
-- 作用：为“按视口加载地块”补充中心点联合索引
-- 执行：mysql -uroot -p land_check < V3__add_plot_center_index.sql
-- 回滚：执行 U3__add_plot_center_index_rollback.sql
-- =====================================================================

SET NAMES utf8mb4;

ALTER TABLE `plot`
  ADD INDEX `idx_center` (`center_lng`, `center_lat`);
