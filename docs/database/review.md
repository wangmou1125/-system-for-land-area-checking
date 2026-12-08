# 数据库表结构审查报告

- **审查日期**：2026-12-08
- **审查对象**：`src/main/resources/db/schema.sql`、`docs/database/land_check_backup_20261201.sql`、本地 `land_check` 库（MySQL 8.0.46）
- **审查方法**：建表脚本与线上库逐列/逐索引比对、实体字段映射核对、数据完整性 SQL、典型查询执行计划
- **整改状态（2026-12-08）**：P0-1（删除用户引用校验）、P0-2（软删除编号复活）、P0-3（一对一唯一键）、P1-1（索引）已落地；数据库已执行 V2–V4 迁移，U2/U3 回滚脚本已在本地验证

---

## 一、总体结论

表结构整体是**清晰、可用**的：20 张表、InnoDB、utf8mb4，主键与时间字段统一，核心业务表都有唯一编号；建表脚本与当前数据库**完全一致**；现有演示数据没有重复、孤儿、面积状态矛盾。

但作为要长期维护、要写进论文的系统，还有 4 类问题：

| 级别 | 问题 | 影响 |
| --- | --- | --- |
| **P0** | 零外键，且删除用户不校验引用 | 删除有地块的农户/有任务的核查员会产生孤儿数据 |
| **P0** | 软删除与 `uk_plot_code` 冲突 | 已删除地块的编号永久占用，手工新建同编号必失败，但导入逻辑又会“复活”该记录 |
| **P0** | 农户/核查员与账号的一对一关系没有唯一键 | 同一账号可能挂多条档案，`limit 1` 取到哪条不确定 |
| **P1** | 6 处高频查询缺索引 | 数据量上来后列表/统计变慢 |
| **P1** | 字典项、区划代码、顶点序号缺唯一约束 | 可产生歧义数据 |
| **P1** | 拐点表冗余存闭合点，且与 GeoJSON 双份存储 | 121 个地块各多 1 个重复顶点；已出现 1 个“有几何、无顶点”的漂移记录 |
| **P1** | `plot.owner_name/owner_phone` 冗余 | 管理员改农户姓名不会同步到地块 |
| **P1** | `feedback_ticket.images` 逗号分隔 | 违反第一范式，无法按图片查询/删除 |
| **P2** | 枚举无 CHECK、标志位可空、排序规则未显式、初始化脚本破坏性 | 规范性/可移植性问题 |

---

## 二、已验证正常的部分

| 检查项 | 结果 |
| --- | --- |
| 表数量 | 20 张，全部 InnoDB |
| schema.sql 与线上库差异 | **0**（列、类型、可空、索引、引擎、排序规则全部一致） |
| 字符集/排序规则 | 库与表均为 `utf8mb4` / `utf8mb4_0900_ai_ci` |
| 外键 / CHECK 约束 | **0 / 0** |
| 数据量 | 用户 24、农户 20、核查员 2、地块 122（121 正常 + 1 软删除）、拐点 2824、任务 12、核查记录 12、工单 5、日志 82 |
| 重复 `farmer.user_id` / `inspector.user_id` | 0 |
| 重复 `region.region_code` / `dict_item(type,value)` | 0 / 0 |
| 重复 `plot_vertex(plot_id,seq)` | 0 |
| 孤儿记录（地块-农户、地块-区划、任务-地块/核查员、记录-地块、工单-地块/农户、回复-工单、附件-地块、变更-地块、任务日志-任务） | **全部 0** |
| 面积计算一致性（差值、差异率、异常状态） | 0 条不一致 |
| 空几何 / 非 Polygon 几何 | 0 / 0（122 条全部为 Polygon） |
| 任务完成时间、工单办结时间与状态 | 当前一致 |
| 地块权属人姓名/电话与农户档案 | 当前一致 |

> 说明：以上“当前一致”只能说明演示数据干净，不能替代约束；直接改库或并发操作仍可能破坏。

---

## 三、问题明细

### P0-1 零外键 + 删除用户不校验引用

**证据**

- `information_schema.REFERENTIAL_CONSTRAINTS` 中 `land_check` 的外键数量为 **0**。
- `UserService.delete()` 只做了“不能删自己 / 至少保留一个管理员”，随后直接删除 `farmer` 或 `inspector` 档案和账号，**没有检查地块、任务、工单**：

```java
if ("FARMER".equals(user.getRole()))
    farmerMapper.delete(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, id));
if ("INSPECTOR".equals(user.getRole()))
    inspectorMapper.delete(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, id));
userMapper.deleteById(id);
```

**会产生什么**

- 删除农户 → `plot.farmer_id`、`feedback_ticket.farmer_id` 指向不存在的档案；
- 删除核查员 → `verify_task.inspector_id`、`verify_record.inspector_id` 变成孤儿；
- 之后按 `farmer_id` 关联查询、统计、导出都会丢数据或报空指针。

**建议（二选一）**

1. **最小改动**：删除前检查引用，存在地块/任务/工单时拒绝删除，提示“请先转移或删除关联数据”。
2. **加外键**（更彻底，见第四节 DDL）：`plot.farmer_id → farmer.id ON DELETE RESTRICT` 等；同时服务层仍要做友好提示，否则会抛数据库异常。

---

### P0-2 软删除与 `uk_plot_code` 冲突

> **整改**：`PlotService.save` 遇到同编号的软删除记录时直接复活原记录，不再提示“编号已存在”；导入逻辑原本已支持复活。

**证据**

- `plot` 上有 `UNIQUE KEY uk_plot_code (plot_code)`，而删除是逻辑删除（`is_deleted=1`），行还在。
- 当前库已有 1 条软删除记录：`id=56, plot_code='P053-2', is_deleted=1`。
- `PlotService.save()` 新建前的重复校验**没有过滤 `is_deleted`**：

```java
if (plotMapper.selectCount(new LambdaQueryWrapper<Plot>()
        .eq(Plot::getPlotCode, req.getPlotCode())) > 0)
    throw new BizException("地块编号已存在");
```

- 但 GeoJSON 导入遇到同编号时会把 `is_deleted` 置回 0（复活记录）。

**结果**

同一编号，手工新建会报“已存在”，导入却能复活，行为不一致；删除后的编号实际上被永久占用。

**建议（二选一）**

- **方案 A（推荐，允许复用）**：增加“仅约束未删除记录”的唯一键，见第四节生成列 DDL；同时把 `save` 的重复校验改为 `is_deleted=0`。
- **方案 B（不允许复用）**：保持现状，但把提示改为“该编号已被历史地块占用”，并让导入也遵守同一策略（不复活），避免两套语义。

---

### P0-3 一对一档案缺唯一键

**证据**

- `farmer.user_id`、`inspector.user_id` 都只有普通索引 `idx_user`，没有 `UNIQUE`。
- `JwtUtil.resolve()` 和 `UserService` 多处用 `.last("limit 1")` 取档案；一旦同一账号出现两条档案，登录后拿到哪条农户/核查员 id 不确定。

**建议**

```sql
ALTER TABLE farmer    ADD UNIQUE KEY uk_farmer_user (user_id);
ALTER TABLE inspector ADD UNIQUE KEY uk_inspector_user (user_id);
```

---

### P1-1 高频查询缺索引

执行计划证据（`EXPLAIN`）：

| 查询 | 当前执行计划 | 说明 |
| --- | --- | --- |
| `verify_task WHERE status=? ORDER BY id DESC` | `type=index, key=PRIMARY` | 反向扫主键，靠 `Using where` 过滤 |
| `feedback_ticket WHERE status=? ORDER BY id DESC` | `type=index, key=PRIMARY` | 同上 |
| `notice WHERE status=1 ORDER BY publish_time DESC LIMIT 5` | `type=ALL, key=NULL`，`Using filesort` | 全表 + 排序 |
| `sys_log WHERE module=? ORDER BY id DESC` | `type=index, key=PRIMARY` | 按模块过滤无索引 |
| `plot WHERE region_id=?` | `type=ALL, key=NULL` | 全表扫 |
| `verify_record WHERE verify_date BETWEEN ? AND ?` | `type=ALL, key=NULL` | 全表扫 |
| `plot WHERE is_deleted=0 AND area_status=?` | `key=idx_status` | 命中单列索引，但可优化为联合索引 |

**建议 DDL**

```sql
ALTER TABLE plot            ADD INDEX idx_region (region_id),
                            ADD INDEX idx_deleted_status (is_deleted, area_status);
ALTER TABLE verify_task     ADD INDEX idx_status (status);
ALTER TABLE feedback_ticket ADD INDEX idx_status (status);
ALTER TABLE verify_record   ADD INDEX idx_verify_date (verify_date),
                            ADD INDEX idx_inspector (inspector_id);
ALTER TABLE notice          ADD INDEX idx_status_publish (status, publish_time);
ALTER TABLE sys_log         ADD INDEX idx_module (module);
ALTER TABLE area_check_batch ADD INDEX idx_importer (importer_id);
ALTER TABLE feedback_ticket ADD INDEX idx_handler (handler_id);
ALTER TABLE plot_change     ADD INDEX idx_operator (operator_id);
```

> 当前数据量很小（百级），加索引对查询提升不明显；但这是演示“面向数据量设计”的必要动作，也便于论文写性能对比。

---

### P1-2 缺少唯一约束

| 表 | 建议唯一键 | 原因 |
| --- | --- | --- |
| `farmer` | `(user_id)` | 账号与农户一对一 |
| `inspector` | `(user_id)` | 账号与核查员一对一 |
| `region` | `(region_code)` | 行政区划代码应唯一（允许 NULL） |
| `dict_item` | `(dict_type_id, item_value)` | 同类型下值不能重复，否则字典映射有歧义 |
| `plot_vertex` | `(plot_id, seq)` | 同一地块序号不能重复 |

当前数据均满足，可直接加；加之前先跑第四节的重复检查 SQL。

---

### P1-3 拐点表：闭合点冗余 + 双份几何

**证据**

- 121 个有顶点的地块，首顶点与末顶点坐标完全相同（GeoJSON 需要闭合，但入库时把闭合点也存成了拐点）。
- 2824 条顶点 = 实际拐点数 + 121 个重复闭合点。
- 已删除的 `P053-2` 有几何（1668 字符）但 **0 条顶点**，说明 `plot.geom` 与 `plot_vertex` 可能漂移。

**建议**

- `replaceVertices()` 跳过最后一个与首点相同的闭合点；
- 以 `plot.geom` 为唯一权威，顶点表作为“可编辑拐点”的派生缓存，提供“按 geom 重建顶点”的修复接口；
- 加 `UNIQUE(plot_id, seq)` 防止重复。

---

### P1-4 冗余字段同步风险

`plot.owner_name`、`plot.owner_phone` 是从 `farmer` 冗余过来的，便于列表展示。现状：

- 农户在“个人中心”改资料 → `UserService.updateProfile()` 会调用 `updatePlotOwnerPhone()` 同步；
- 管理员在“用户管理”改农户 → `UserService.update()` 只更新 `farmer`，**不同步 plot**。

当前数据 0 漂移，但这是一颗定时炸弹。建议：

- 管理员更新农户后同样同步 `plot.owner_name/owner_phone`；或
- 去掉冗余列，列表查询时 join `farmer`。

---

### P1-5 `feedback_ticket.images` 违反第一范式

图片地址用逗号拼在 `text` 里，无法按图片查询、删除、排序，也不方便挂接 `file_info`。建议：

```sql
CREATE TABLE feedback_image (
  id BIGINT NOT NULL AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  file_id BIGINT DEFAULT NULL,
  image_url VARCHAR(300) NOT NULL,
  sort INT DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_ticket (ticket_id)
);
```

或至少改成 JSON 列并加 `CHECK (JSON_VALID(images))`。

---

### P2：规范性与可移植性

1. **标志位可空**：`plot.is_deleted`、`plot.overlap_flag`、`notice.status`、`sys_user.status`、`farmer.status` 等建议 `NOT NULL DEFAULT`。
2. **枚举无 CHECK**：`role`、`area_status`、`verify_task.status`、`feedback_ticket.status`、`notice.status`、`region.level` 都是字符串/整数，建议加 CHECK（MySQL 8.0.16+ 生效）或统一走字典表。
3. **排序规则未显式**：`schema.sql` 表定义只有 `DEFAULT CHARSET=utf8mb4`，依赖库默认排序规则；换一台 MySQL 可能变成 `utf8mb4_general_ci`。建议显式 `COLLATE=utf8mb4_0900_ai_ci`。
4. **初始化脚本是破坏性的**：`schema.sql` 开头 `DROP TABLE`，误执行会清空数据；建议拆成“初始化”和“迁移”，后续用 Flyway 管理。
5. **时间字段不闭环**：`verify_task.finish_time` 在 DONE 时写入，但状态从 DONE 改回 PROCESSING 时不会清空；建议在 `updateTaskStatus` 中置空。
6. **死字段**：`sys_log.cost_time` 82 条全部为 NULL，`LogService` 从未赋值；要么由拦截器填充，要么删列。
7. **缺 update_time**：`notice`、`dict_type`、`dict_item` 没有更新时间，公告被编辑后无法审计。
8. **软删除缺删除时间**：`plot` 只有 `is_deleted`，没有 `deleted_at`，无法知道何时删除。
9. **草稿公告可见**：`/api/notices` 列表没有角色限制，会返回 `status=0` 的草稿（前端公告页调用的是这个接口）；这是接口权限问题，不是表结构问题，但顺带发现。
10. **身份证明文**：`farmer.id_card` 明文存储，建议加密或至少展示脱敏。
11. **批次统计不全**：`area_check_batch` 只有 `plot_count/abnormal_count`，跳过/失败数量塞在 `remark` 文本里；建议加 `skipped_count/error_count`。
12. **枚举值冗余**：`plot_change.change_type` 的 `OWNER/OTHER`、`verify_task.task_type` 的 `FEEDBACK/CHANGE` 当前从未写入，要么实现要么收敛取值范围。
13. **文件去重**：`file_info` 没有 hash，相同文件会重复存储。

---

## 四、建议执行的 DDL

> 以下脚本**尚未执行**。先备份，再在测试库验证；按“索引 → 唯一键 → CHECK → 外键”的顺序执行。

### 0. 执行前检查（都应返回 0 行）

```sql
SELECT user_id, COUNT(*) FROM farmer    WHERE user_id IS NOT NULL GROUP BY user_id HAVING COUNT(*)>1;
SELECT user_id, COUNT(*) FROM inspector WHERE user_id IS NOT NULL GROUP BY user_id HAVING COUNT(*)>1;
SELECT region_code, COUNT(*) FROM region WHERE region_code IS NOT NULL GROUP BY region_code HAVING COUNT(*)>1;
SELECT dict_type_id, item_value, COUNT(*) FROM dict_item GROUP BY dict_type_id, item_value HAVING COUNT(*)>1;
SELECT plot_id, seq, COUNT(*) FROM plot_vertex GROUP BY plot_id, seq HAVING COUNT(*)>1;
```

### 1. 索引

```sql
ALTER TABLE plot            ADD INDEX idx_region (region_id),
                            ADD INDEX idx_deleted_status (is_deleted, area_status);
ALTER TABLE verify_task     ADD INDEX idx_status (status);
ALTER TABLE feedback_ticket ADD INDEX idx_status (status),
                            ADD INDEX idx_handler (handler_id);
ALTER TABLE verify_record   ADD INDEX idx_verify_date (verify_date),
                            ADD INDEX idx_inspector (inspector_id);
ALTER TABLE notice          ADD INDEX idx_status_publish (status, publish_time);
ALTER TABLE sys_log         ADD INDEX idx_module (module);
ALTER TABLE area_check_batch ADD INDEX idx_importer (importer_id);
ALTER TABLE plot_change     ADD INDEX idx_operator (operator_id);
```

### 2. 唯一键

```sql
ALTER TABLE farmer       ADD UNIQUE KEY uk_farmer_user (user_id);
ALTER TABLE inspector    ADD UNIQUE KEY uk_inspector_user (user_id);
ALTER TABLE region       ADD UNIQUE KEY uk_region_code (region_code);
ALTER TABLE dict_item    ADD UNIQUE KEY uk_type_value (dict_type_id, item_value);
ALTER TABLE plot_vertex  ADD UNIQUE KEY uk_plot_seq (plot_id, seq);
```

### 3. 软删除下的地块编号唯一（方案 A）

```sql
-- 仅对未删除记录生效；已删除记录保留原编号但不再占用唯一约束
ALTER TABLE plot ADD COLUMN active_plot_code VARCHAR(50)
  GENERATED ALWAYS AS (IF(is_deleted = 0, plot_code, NULL)) STORED;
ALTER TABLE plot ADD UNIQUE KEY uk_active_plot_code (active_plot_code);
ALTER TABLE plot DROP INDEX uk_plot_code;
ALTER TABLE plot ADD INDEX idx_plot_code (plot_code);
```

> 生成列不需要在实体中映射，MyBatis-Plus 插入/更新不会触碰它。若不想引入生成列，就采用“编号永不复用”的策略，并修正提示语与导入逻辑。

### 4. CHECK 与 NOT NULL（可选，先确认无 NULL）

```sql
ALTER TABLE sys_user  MODIFY status TINYINT NOT NULL DEFAULT 1;
ALTER TABLE farmer    MODIFY status TINYINT NOT NULL DEFAULT 1;
ALTER TABLE inspector MODIFY status TINYINT NOT NULL DEFAULT 1;
ALTER TABLE plot      MODIFY is_deleted TINYINT NOT NULL DEFAULT 0,
                      MODIFY overlap_flag TINYINT NOT NULL DEFAULT 0;
ALTER TABLE notice    MODIFY status TINYINT NOT NULL DEFAULT 1;

ALTER TABLE sys_user ADD CONSTRAINT chk_user_role CHECK (role IN ('ADMIN','INSPECTOR','FARMER'));
ALTER TABLE plot     ADD CONSTRAINT chk_area_status CHECK (area_status IN ('NORMAL','ABNORMAL','UNMEASURED'));
ALTER TABLE verify_task ADD CONSTRAINT chk_task_status CHECK (status IN ('PENDING','PROCESSING','DONE'));
ALTER TABLE feedback_ticket ADD CONSTRAINT chk_ticket_status CHECK (status IN ('PENDING','PROCESSING','DONE','REJECTED'));
ALTER TABLE notice   ADD CONSTRAINT chk_notice_status CHECK (status IN (0,1));
ALTER TABLE region   ADD CONSTRAINT chk_region_level CHECK (`level` BETWEEN 1 AND 5);
```

### 5. 外键（可选，建议先补服务层校验）

```sql
ALTER TABLE plot ADD CONSTRAINT fk_plot_farmer  FOREIGN KEY (farmer_id) REFERENCES farmer(id)  ON DELETE RESTRICT,
                 ADD CONSTRAINT fk_plot_region  FOREIGN KEY (region_id) REFERENCES region(id)  ON DELETE RESTRICT;
ALTER TABLE plot_vertex     ADD CONSTRAINT fk_vertex_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE CASCADE;
ALTER TABLE plot_attachment ADD CONSTRAINT fk_attach_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE CASCADE;
ALTER TABLE plot_change     ADD CONSTRAINT fk_change_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE CASCADE;
ALTER TABLE verify_task     ADD CONSTRAINT fk_task_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE RESTRICT,
                            ADD CONSTRAINT fk_task_inspector FOREIGN KEY (inspector_id) REFERENCES inspector(id) ON DELETE SET NULL;
ALTER TABLE verify_record   ADD CONSTRAINT fk_record_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE RESTRICT;
ALTER TABLE verify_task_log ADD CONSTRAINT fk_log_task FOREIGN KEY (task_id) REFERENCES verify_task(id) ON DELETE CASCADE;
ALTER TABLE feedback_ticket ADD CONSTRAINT fk_ticket_plot FOREIGN KEY (plot_id) REFERENCES plot(id) ON DELETE RESTRICT,
                            ADD CONSTRAINT fk_ticket_farmer FOREIGN KEY (farmer_id) REFERENCES farmer(id) ON DELETE SET NULL;
ALTER TABLE feedback_reply  ADD CONSTRAINT fk_reply_ticket FOREIGN KEY (ticket_id) REFERENCES feedback_ticket(id) ON DELETE CASCADE;
ALTER TABLE farmer          ADD CONSTRAINT fk_farmer_user FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE;
ALTER TABLE inspector       ADD CONSTRAINT fk_inspector_user FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE;
ALTER TABLE region          ADD CONSTRAINT fk_region_parent FOREIGN KEY (parent_id) REFERENCES region(id) ON DELETE RESTRICT;
```

> 注意：`region.parent_id=0` 是虚拟根，加外键前需要把根节点的 `parent_id` 改为 NULL，否则 0 找不到父记录。这是建议暂缓外键的主要原因之一。

---

## 五、执行建议

1. **先备份**：`mysqldump -uroot -p --databases land_check > backup_before_optimize.sql`。
2. **在 `test` 分支和测试库上执行**，不要直接改演示库。
3. **顺序**：索引（在线 DDL，百级数据秒级完成）→ 唯一键（先跑重复检查）→ NOT NULL/CHECK → 外键（需先处理 `region.parent_id=0`）。
4. **同步更新** `src/main/resources/db/schema.sql`，并考虑引入 Flyway，把这次变更作为 `V2__optimize_constraints.sql`。
5. **回归验证**：重新跑新增地块、导入、删除用户、删除区划、公告首页、任务列表、月度统计，确认约束不会误伤正常流程。

---

## 六、优先级建议（如果时间有限）

1. 先做 **P0-1 服务层引用校验** + **P0-3 唯一键**（改动小、风险低）。
2. 再做 **P1-1 索引**（纯收益）。
3. **P0-2 软删除编号策略**需要产品决策，放到服务层一起改。
4. 外键与 CHECK 作为“规范化完善”放到论文的“数据库设计”章节，不一定要在答辩前全部落地。
