-- 农村耕地确权土地面积核查系统 数据库结构（共 20 张表）
CREATE DATABASE IF NOT EXISTS `land_check` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `land_check`;

DROP TABLE IF EXISTS `plot_vertex`;
DROP TABLE IF EXISTS `plot_attachment`;
DROP TABLE IF EXISTS `plot_change`;
DROP TABLE IF EXISTS `verify_record`;
DROP TABLE IF EXISTS `verify_task_log`;
DROP TABLE IF EXISTS `verify_task`;
DROP TABLE IF EXISTS `feedback_reply`;
DROP TABLE IF EXISTS `feedback_ticket`;
DROP TABLE IF EXISTS `area_check_batch`;
DROP TABLE IF EXISTS `plot`;
DROP TABLE IF EXISTS `farmer`;
DROP TABLE IF EXISTS `inspector`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `region`;
DROP TABLE IF EXISTS `sys_config`;
DROP TABLE IF EXISTS `sys_log`;
DROP TABLE IF EXISTS `notice`;
DROP TABLE IF EXISTS `dict_item`;
DROP TABLE IF EXISTS `dict_type`;
DROP TABLE IF EXISTS `file_info`;

CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(50) NOT NULL COMMENT '登录账号',
  `password` varchar(100) NOT NULL COMMENT 'BCrypt密码',
  `real_name` varchar(50) DEFAULT NULL COMMENT '姓名',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `role` varchar(20) NOT NULL COMMENT 'ADMIN/INSPECTOR/FARMER',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像',
  `status` tinyint DEFAULT '1' COMMENT '1启用 0禁用',
  `failed_attempts` int NOT NULL DEFAULT '0' COMMENT '连续登录失败次数',
  `locked_until` datetime DEFAULT NULL COMMENT '锁定截止时间',
  `token_version` int NOT NULL DEFAULT '0' COMMENT '令牌版本，改密/登出递增',
  `last_login_time` datetime DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_role` (`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

CREATE TABLE `farmer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL COMMENT '关联账号',
  `farmer_name` varchar(50) NOT NULL COMMENT '农户姓名',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `id_card` varchar(30) DEFAULT NULL COMMENT '身份证号',
  `gender` varchar(10) DEFAULT NULL,
  `village_group` varchar(100) DEFAULT NULL COMMENT '村组',
  `region_id` bigint DEFAULT NULL COMMENT '所属村',
  `address` varchar(200) DEFAULT NULL,
  `status` tinyint DEFAULT '1',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_farmer_user` (`user_id`),
  KEY `idx_name` (`farmer_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农户档案表';

CREATE TABLE `inspector` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL COMMENT '关联账号',
  `inspector_name` varchar(50) NOT NULL COMMENT '核查员姓名',
  `phone` varchar(20) DEFAULT NULL,
  `org_name` varchar(100) DEFAULT NULL COMMENT '所属单位',
  `job_title` varchar(50) DEFAULT NULL COMMENT '职务',
  `status` tinyint DEFAULT '1',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inspector_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='核查人员表';

CREATE TABLE `region` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT '0' COMMENT '父级id',
  `region_name` varchar(100) NOT NULL COMMENT '区划名称',
  `region_code` varchar(30) DEFAULT NULL COMMENT '区划代码',
  `level` tinyint DEFAULT '1' COMMENT '1省2市3县4镇5村',
  `sort` int DEFAULT '0',
  `status` tinyint DEFAULT '1',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行政区划表';

CREATE TABLE `plot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `plot_code` varchar(50) NOT NULL COMMENT '地块编号',
  `region_id` bigint DEFAULT NULL COMMENT '所属村',
  `village_group` varchar(100) DEFAULT NULL COMMENT '村组',
  `farmer_id` bigint DEFAULT NULL COMMENT '权属农户',
  `owner_name` varchar(50) DEFAULT NULL COMMENT '权属人姓名',
  `owner_phone` varchar(20) DEFAULT NULL COMMENT '权属人电话',
  `land_type` varchar(30) DEFAULT NULL COMMENT '地类',
  `confirm_area` decimal(12,4) DEFAULT NULL COMMENT '确权登记面积（亩）',
  `measured_area` decimal(12,4) DEFAULT NULL COMMENT '实测面积（亩）',
  `diff_area` decimal(12,4) DEFAULT NULL COMMENT '面积差（亩）',
  `diff_rate` decimal(8,2) DEFAULT NULL COMMENT '差异率（%）',
  `area_status` varchar(20) DEFAULT 'UNMEASURED' COMMENT 'NORMAL/ABNORMAL/UNMEASURED',
  `overlap_flag` tinyint DEFAULT '0' COMMENT '是否重叠冲突',
  `overlap_info` varchar(500) DEFAULT NULL COMMENT '重叠冲突说明',
  `geom` longtext COMMENT 'GeoJSON几何',
  `center_lng` decimal(12,8) DEFAULT NULL,
  `center_lat` decimal(12,8) DEFAULT NULL,
  `address` varchar(200) DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `is_deleted` tinyint DEFAULT '0',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plot_code` (`plot_code`),
  KEY `idx_farmer` (`farmer_id`),
  KEY `idx_status` (`area_status`),
  KEY `idx_village` (`village_group`),
  KEY `idx_region` (`region_id`),
  KEY `idx_deleted_status` (`is_deleted`, `area_status`),
  KEY `idx_center` (`center_lng`, `center_lat`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='确权地块表';

CREATE TABLE `plot_vertex` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `plot_id` bigint NOT NULL,
  `seq` int NOT NULL COMMENT '拐点序号',
  `lng` decimal(12,8) NOT NULL,
  `lat` decimal(12,8) NOT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_plot` (`plot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='地块拐点坐标表';

CREATE TABLE `plot_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `plot_id` bigint NOT NULL,
  `file_name` varchar(200) NOT NULL COMMENT '存储文件名',
  `original_name` varchar(200) DEFAULT NULL,
  `file_type` varchar(30) DEFAULT NULL COMMENT '材料类型',
  `file_path` varchar(300) DEFAULT NULL,
  `file_size` bigint DEFAULT NULL,
  `uploader_id` bigint DEFAULT NULL,
  `upload_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `remark` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_plot` (`plot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='地块权属及佐证材料表';

CREATE TABLE `verify_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(50) NOT NULL,
  `task_name` varchar(150) NOT NULL,
  `plot_id` bigint NOT NULL,
  `inspector_id` bigint DEFAULT NULL,
  `task_type` varchar(30) DEFAULT 'ROUTINE' COMMENT 'ROUTINE例行/FEEDBACK异议/CHANGE变更',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/DONE',
  `plan_date` date DEFAULT NULL,
  `finish_time` datetime DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_code` (`task_code`),
  KEY `idx_plot` (`plot_id`),
  KEY `idx_inspector` (`inspector_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='核查任务表';

CREATE TABLE `verify_task_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint NOT NULL,
  `operator_id` bigint DEFAULT NULL,
  `action` varchar(50) DEFAULT NULL COMMENT '操作',
  `content` varchar(500) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='核查任务流转日志表';

CREATE TABLE `verify_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_id` bigint DEFAULT NULL,
  `plot_id` bigint NOT NULL,
  `inspector_id` bigint DEFAULT NULL,
  `measured_area` decimal(12,4) DEFAULT NULL,
  `confirm_area` decimal(12,4) DEFAULT NULL,
  `diff_area` decimal(12,4) DEFAULT NULL,
  `diff_rate` decimal(8,2) DEFAULT NULL,
  `is_abnormal` tinyint DEFAULT '0',
  `conclusion` varchar(1000) DEFAULT NULL COMMENT '核查结论',
  `verify_date` date DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_plot` (`plot_id`),
  KEY `idx_task` (`task_id`),
  KEY `idx_verify_date` (`verify_date`),
  KEY `idx_inspector` (`inspector_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='核查记录表';

CREATE TABLE `plot_change` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `plot_id` bigint NOT NULL,
  `change_type` varchar(30) DEFAULT NULL COMMENT 'AREA/OWNER/GEOM/OTHER',
  `before_data` longtext,
  `after_data` longtext,
  `reason` varchar(500) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `change_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_plot` (`plot_id`),
  KEY `idx_operator` (`operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='地块变更留痕表';

CREATE TABLE `feedback_ticket` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ticket_code` varchar(50) NOT NULL,
  `plot_id` bigint NOT NULL,
  `farmer_id` bigint DEFAULT NULL,
  `title` varchar(150) NOT NULL,
  `content` varchar(2000) DEFAULT NULL,
  `contact_phone` varchar(20) DEFAULT NULL,
  `images` text COMMENT '图片地址，逗号分隔',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/DONE/REJECTED',
  `handler_id` bigint DEFAULT NULL,
  `handle_result` varchar(1000) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `handle_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ticket_code` (`ticket_code`),
  KEY `idx_farmer` (`farmer_id`),
  KEY `idx_plot` (`plot_id`),
  KEY `idx_status` (`status`),
  KEY `idx_handler` (`handler_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农户异议反馈工单表';

CREATE TABLE `feedback_reply` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ticket_id` bigint NOT NULL,
  `user_id` bigint DEFAULT NULL,
  `user_name` varchar(50) DEFAULT NULL,
  `content` varchar(1000) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_ticket` (`ticket_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工单回复表';

CREATE TABLE `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_key` varchar(80) NOT NULL,
  `config_name` varchar(100) DEFAULT NULL,
  `config_value` varchar(500) DEFAULT NULL,
  `remark` varchar(300) DEFAULT NULL,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置表';

CREATE TABLE `sys_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `username` varchar(50) DEFAULT NULL,
  `module` varchar(50) DEFAULT NULL,
  `action` varchar(100) DEFAULT NULL,
  `method` varchar(20) DEFAULT NULL,
  `params` varchar(1000) DEFAULT NULL,
  `ip` varchar(50) DEFAULT NULL,
  `cost_time` bigint DEFAULT NULL COMMENT '耗时ms',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_time` (`create_time`),
  KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

CREATE TABLE `notice` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(150) NOT NULL,
  `content` text,
  `type` varchar(30) DEFAULT 'NOTICE' COMMENT 'NOTICE通知/POLICY政策/WORK工作',
  `publisher_id` bigint DEFAULT NULL,
  `status` tinyint DEFAULT '1' COMMENT '1发布 0草稿',
  `publish_time` datetime DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_status_publish` (`status`, `publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知公告表';

CREATE TABLE `dict_type` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dict_code` varchar(50) NOT NULL,
  `dict_name` varchar(100) DEFAULT NULL,
  `status` tinyint DEFAULT '1',
  `remark` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典类型表';

CREATE TABLE `dict_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dict_type_id` bigint NOT NULL,
  `item_label` varchar(100) NOT NULL,
  `item_value` varchar(100) NOT NULL,
  `sort` int DEFAULT '0',
  `status` tinyint DEFAULT '1',
  PRIMARY KEY (`id`),
  KEY `idx_type` (`dict_type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典项表';

CREATE TABLE `file_info` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `file_name` varchar(200) NOT NULL,
  `original_name` varchar(200) DEFAULT NULL,
  `file_path` varchar(300) DEFAULT NULL,
  `file_size` bigint DEFAULT NULL,
  `file_type` varchar(50) DEFAULT NULL,
  `biz_type` varchar(30) DEFAULT NULL COMMENT 'PLOT/FEEDBACK/AVATAR',
  `biz_id` bigint DEFAULT NULL,
  `uploader_id` bigint DEFAULT NULL,
  `upload_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_biz` (`biz_type`,`biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件信息表';

CREATE TABLE `area_check_batch` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `batch_code` varchar(50) NOT NULL,
  `batch_name` varchar(150) DEFAULT NULL,
  `plot_count` int DEFAULT '0',
  `abnormal_count` int DEFAULT '0',
  `importer_id` bigint DEFAULT NULL,
  `import_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_batch_code` (`batch_code`),
  KEY `idx_importer` (`importer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面积核查导入批次表';
