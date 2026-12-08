# 优化待办（TODO）

> 基于 2026-12-02 的代码审查整理，面向毕业设计答辩与后续维护。
>
> 优先级：**P0** 必须修（正确性/安全）· **P1** 强烈建议（性能/可扩展）· **P2** 加分项（选 2–3 个做透）· **P3** 工程化与论文材料。
> 每项标注位置、改法、验收标准与预估工时，可按排期直接执行。

---

## 0. 已完成

- [x] 编写项目 README，说明功能、架构、数据库、启动方式与接口
- [x] Git 初始化，主分支 `main`，已推送到 GitHub 私有仓库
- [x] 后端核心类补充中文注释（common / config / util / service / controller）
- [x] 实体、DTO、Mapper 补充类级注释
- [x] 前端入口、路由、状态、工具函数与页面组件补充注释
- [x] 删除用户前校验关联数据（地块/工单/任务/核查记录）
- [x] 数据库唯一约束与查询索引（V2 迁移）
- [x] 目录规范化：docs / deploy / scripts / CI / 单元测试
- [x] P1 核心性能优化：STRtree、SQL 聚合、索引、按需引入、N+1 修复
- [x] P0 安全与正确性：只读 GET、登录锁定/令牌失效、参数校验、上传校验、异常与配置收敛
- [x] P2 台账导出：核查台账 Excel、村级报告打印、审计日志

---

## 1. P0：正确性与安全

### 1.1 修复 GET 接口写库

> **状态：已完成**：GET 只返回已标记冲突地块，检测统一走 POST，并加事务。

- **现状**：`GET /api/plots/overlaps` 调用 `OverlapService.detect()`，内部会 `updateById` 回写地块重叠标记。GET 非幂等，刷新页面、预取、爬虫都会触发全量重算。
- **位置**：[PlotController.java](src/main/java/com/land/landcheck/controller/PlotController.java)、[OverlapService.java](src/main/java/com/land/landcheck/service/OverlapService.java)
- **改法**：
  - `GET /overlaps` 只查询 `overlap_flag = 1` 的地块与冲突说明，不写库；
  - 保留 `POST /detect-overlaps` 执行检测，并给 `detect()` 加 `@Transactional`；
  - 前端「重叠检测」按钮继续调用 POST。
- **验收**：连续调用 GET 不产生 UPDATE 语句；检测结果与 POST 一致。
- **预估**：0.5 天

### 1.2 重叠检测性能与实现

> **状态：已完成**：P1 阶段已改为 STRtree 索引，去掉循环内查找并加事务。

- **现状**：全量两两比较 O(n²)；候选对里还用 `plots.stream().filter` 线性找对象；每个地块单独 `updateById`；无事务。
- **位置**：[OverlapService.java](src/main/java/com/land/landcheck/service/OverlapService.java)
- **改法**：
  - 预建 `Map<Long, Plot>`，去掉循环内查找；
  - 用 JTS `STRtree` 建空间索引，先查候选再求交；
  - 标记变化的地块批量更新；
  - 检测过程加事务。
- **验收**：1 万个合成地块检测耗时 < 2 秒（当前实现预计数十秒）；结果与暴力算法一致。
- **预估**：1 天

### 1.3 支持 MultiPolygon 与内环

> **状态：已完成**：GeoUtil / PlotService / OverlapService 已改为完整 JTS 几何；内环面积按外环减内环，MultiPolygon 逐面累加；多部件编辑时表单锁定边界、仅允许修改属性。

- **现状**：`GeoUtil.parseRing` 对 MultiPolygon 只取第一个面，内环（洞）直接丢弃，`toGeoJson` 永远写回单外环 Polygon。带洞地块面积会偏大，二次编辑后数据不可逆。
- **位置**：[GeoUtil.java](src/main/java/com/land/landcheck/util/GeoUtil.java)、[PlotService.java](src/main/java/com/land/landcheck/service/PlotService.java)
- **改法**：
  - 几何解析保留全部面与内环；
  - 面积、重叠检测改用完整 JTS 几何；
  - 存储仍用 GeoJSON，但不要降级为单外环。
- **验收**：带洞多边形面积等于外环减内环；MultiPolygon 导入后面积与 QGIS 一致。
- **预估**：1 天

### 1.4 统一面积公式

> **状态：已完成**：前端改为调用后端 `/plots/calc-area`，运行时以 GeoUtil 为唯一口径；`scripts/seed.js` 仅用于生成演示数据。

- **现状**：同一球面公式存在三份实现：`GeoUtil`、`scripts/seed.js`、`frontend/src/utils/geo.js`，改一处容易造成三处不一致。
- **改法**：以后端为唯一权威；前端只用于表单预览并注明“以后端结果为准”；种子脚本直接复用同一公式或调用导入接口。
- **验收**：同一 GeoJSON 在前端预览、后端入库、种子数据中的面积误差 < 0.01 亩。
- **预估**：0.5 天

### 1.5 登录安全加固

> **状态：已完成**：连续 5 次失败锁定 15 分钟；JWT 增加 token_version，登出/改密/重置/禁用后旧令牌失效；密钥外置。

- **现状**：无失败次数限制/锁定；`logout` 只写日志，JWT 仍然有效；密钥与数据库口令硬编码在配置里。
- **位置**：[UserService.java](src/main/java/com/land/landcheck/service/UserService.java)、[AuthController.java](src/main/java/com/land/landcheck/controller/AuthController.java)、[application.properties](src/main/resources/application.properties)
- **改法**：
  - 记录失败次数，5 次锁定 15 分钟（内存 Map 或 DB 字段即可）；
  - 增加 `token_version` 字段，改密/登出后旧令牌失效；
  - 密钥、数据库口令改为环境变量；
  - 生产环境关闭 CORS 通配。
- **验收**：连续错误密码第 6 次提示锁定；改密后旧 token 返回 401。
- **预估**：1 天

### 1.6 请求参数校验

> **状态：已完成**：PlotSaveReq/VerifyReq/FeedbackReq/HandleReq/UserSaveReq/ProfileReq 已加校验注解，控制器启用 @Valid。

- **现状**：除登录、改密外，`PlotSaveReq`、`VerifyReq`、`FeedbackReq` 等基本没有校验注解，依赖 Service 零散判断。
- **改法**：DTO 加 `@NotBlank/@NotNull/@DecimalMin/@Size`，Controller 加 `@Validated`，统一由全局异常处理器返回 400。
- **验收**：提交空坐标、负面积、超长标题均返回明确字段错误。
- **预估**：0.5 天

### 1.7 上传安全

> **状态：已完成**：扩展名白名单 + 文件头校验，拦截改扩展名的非图片/文档。

- **现状**：仅按扩展名白名单校验，文件内容可伪造；任意登录用户可调用上传接口。
- **位置**：[FileService.java](src/main/java/com/land/landcheck/service/FileService.java)、[FileController.java](src/main/java/com/land/landcheck/controller/FileController.java)
- **改法**：校验文件头 magic number；图片重编码去除脚本；按用户限制配额；上传接口加登录与业务角色校验。
- **验收**：把 `.exe` 改名为 `.jpg` 上传被拒绝。
- **预估**：0.5 天

### 1.8 异常信息与跨域收敛

> **状态：已完成**：未知异常只返回统一提示；CORS 改为白名单配置。

- **现状**：全局异常把原始 `e.getMessage()` 返回前端；CORS 允许所有来源。
- **位置**：[GlobalExceptionHandler.java](src/main/java/com/land/landcheck/config/GlobalExceptionHandler.java)、[WebConfig.java](src/main/java/com/land/landcheck/config/WebConfig.java)
- **改法**：生产环境返回统一话术，详细堆栈只写日志；CORS 白名单化。
- **验收**：构造 SQL 异常时前端只看到“系统繁忙”。
- **预估**：0.5 天

### 1.9 配置与仓库卫生

> **状态：已完成**：数据库口令与 JWT 密钥移入 gitignore 的 config/local.properties，并支持环境变量；清理空代码块。

- [ ] 把数据库口令移入 `application-local.properties`（加入 `.gitignore`）或用环境变量
- [ ] 确认根目录多出的 `package-lock.json` 是否为误生成，是则删除
- [ ] 清理 [VerifyService.java](src/main/java/com/land/landcheck/service/VerifyService.java) 中空的 `if ("INSPECTOR"...) { }` 代码块
- [ ] 关闭 `mybatis-plus.configuration.log-impl=StdOutImpl`，避免生产刷屏

---

## 2. P1：性能与可扩展

### 2.1 空间索引

> **状态：已完成**：采用方案 B（JTS STRtree），先按包围盒筛候选再精确求交；演示数据 121 个地块检测出 4 组冲突。

- **现状**：`plot.geom` 为 `longtext`，无法建空间索引，所有几何计算都在应用层全量做。
- **改法（二选一）**：
  - 方案 A（推荐）：MySQL 8 增加 `GEOMETRY NOT NULL SRID 4326` 列 + `SPATIAL INDEX`，用 `ST_Intersects` 先筛候选；
  - 方案 B：应用层用 JTS STRtree（改动小，论文好写性能对比）。
- **验收**：1 万地块下，候选对筛选耗时下降一个数量级。
- **预估**：1–1.5 天

### 2.2 工作台统计改为 SQL 聚合

> **状态：已完成**：总览、村组、地类、月度趋势、工单状态全部改为聚合 SQL，最近记录改为批量回查。

- **现状**：[DashboardService.java](src/main/java/com/land/landcheck/service/DashboardService.java) 一次性加载全部地块到内存聚合；近 6 个月趋势逐月 `count`，共 6 次查询。
- **改法**：用 `GROUP BY village_group/area_status` 一条 SQL 出村组统计；月度趋势用 `GROUP BY DATE_FORMAT(verify_date,'%Y-%m')` 一条 SQL。
- **验收**：工作台接口 SQL 数量从 10+ 降到 4 条以内。
- **预估**：0.5 天

### 2.3 补充数据库索引

> **状态：已完成**：V2 迁移已应用，覆盖 plot/verify_task/feedback_ticket/verify_record/notice/sys_log 等表。

```sql
ALTER TABLE verify_task      ADD INDEX idx_status (status);
ALTER TABLE feedback_ticket  ADD INDEX idx_status (status);
ALTER TABLE verify_record    ADD INDEX idx_verify_date (verify_date);
ALTER TABLE plot             ADD INDEX idx_region (region_id);
ALTER TABLE plot             ADD INDEX idx_deleted_status (is_deleted, area_status);
ALTER TABLE sys_log          ADD INDEX idx_user (user_id);
```

- 同步更新 [schema.sql](src/main/resources/db/schema.sql)，避免新环境漏建。
- **验收**：`EXPLAIN` 显示列表查询命中索引，不再全表扫描。
- **预估**：0.5 天

### 2.4 导入异步化

> **状态：已完成**：批量预加载 + 独立线程池异步任务 + 任务状态轮询 + 失败明细 CSV；任务状态暂存内存，应用重启后丢失。

- **现状**：[PlotService.java](src/main/java/com/land/landcheck/service/PlotService.java) 的 `importGeoJson` 整个文件一个事务，每个要素先 `selectOne` 再插入/更新，大文件会长时间占用连接与锁。
- **改法**：
  - 按地块编号批量查询已存在记录，内存比对后 `saveBatch`；
  - 大文件拆分批次提交，异步执行并返回任务 id；
  - 前端轮询进度，失败行导出 CSV 回执。
- **验收**：1 万要素导入不超时，失败行可下载。
- **预估**：1.5 天

### 2.5 地图渲染优化

> **状态：已完成**：Canvas 渲染、按视口增量加载、Douglas-Peucker 几何抽稀、关键字防抖。

- **现状**：[MapView.vue](frontend/src/views/MapView.vue) 一次性拉取全部地块，每块创建一个 `L.polygon`，且 `preferCanvas: false`。
- **改法**：`preferCanvas: true`；按视口/村组增量加载；`turf.simplify` 简化几何；关键字筛选加防抖。
- **验收**：5000 个地块下地图拖动、缩放保持流畅。
- **预估**：1 天

### 2.6 前端按需引入

> **状态：已完成**：Element Plus 按需引入 + ECharts 模块化；首屏 JS 1.29MB→0.57MB，Dashboard 1.05MB→0.53MB，CSS 387KB→92KB。

- **现状**：[main.js](frontend/src/main.js) 全量引入 Element Plus 并注册全部图标，首屏包体偏大。
- **改法**：`unplugin-vue-components` + `unplugin-auto-import` 按需引入；图标改为按需注册。
- **验收**：`npm run build` 后首屏 JS 体积下降 40% 以上。
- **预估**：0.5 天

### 2.7 修复工单列表 N+1

> **状态：已完成**：一次 GROUP BY 查询回复数并回填分页结果。

- **现状**：[FeedbackService.java](src/main/java/com/land/landcheck/service/FeedbackService.java) 的 `page` 方法对每条工单单独 `count` 回复数。
- **改法**：一次 `GROUP BY ticket_id` 查出回复数，再回填到分页结果。
- **验收**：单页 10 条工单的 SQL 数量从 11 条降到 4 条以内。
- **预估**：0.5 天

---

## 3. P2：功能加分（建议选 2–3 个做透）

### 3.1 现场取证（推荐，演示效果最好）

- [ ] 移动端自适应核查页面
- [ ] 调用摄像头拍照上传，写入 EXIF 时间与 GPS
- [ ] 图片加水印（地块编号、核查人、时间）
- [ ] 离线暂存 + 恢复网络后补传（PWA / IndexedDB）

**预估**：2–3 天

### 3.2 批量派单与多级审核（推荐，体现流程建模）

- [ ] 按异常/重叠条件批量选择地块，一键生成核查任务
- [ ] 任务指派给指定核查员
- [ ] 核查员提交 → 所长复核 → 通过/驳回（附原因）
- [ ] 状态机：PENDING → PROCESSING → REVIEWING → DONE / REJECTED

**预估**：2–3 天

### 3.3 核查台账导出（推荐，政务刚需）

> **状态：已完成**：核查台账按当前筛选导出 xlsx（SheetJS）；村级报告含统计表与地图截图，通过浏览器打印/另存 PDF；导出接口写入审计日志。

- [x] 地块核查台账导出 Excel（含筛选条件与汇总页）
- [x] 村级核查报告导出 PDF（统计表 + 地图截图，浏览器打印）
- [x] 导出操作写入审计日志

**预估**：2 天

### 3.4 数据质量规则检查

- [ ] 自相交、尖刺、重复点、面积突变、跨村界检查
- [ ] 生成质量问题清单，支持一键定位到地块
- [ ] 论文可写成“规则引擎”章节

**预估**：2 天

### 3.5 站内待办与消息

- [ ] 任务指派、工单回复、审核结果生成站内消息
- [ ] 顶栏未读数与消息列表
- [ ] 可选 WebSocket 推送

**预估**：1.5 天

### 3.6 坐标系统一

- [ ] 明确数据来源坐标系（WGS84 / GCJ-02 / CGCS2000）
- [ ] 增加坐标转换工具，导入时统一为一种坐标系
- [ ] 论文中说明底图与数据的坐标一致性

**预估**：1 天

### 3.7 任务超期提醒

- [ ] 依据 `plan_date` 标记临期/超期任务
- [ ] 定时任务生成提醒（可用 `@Scheduled`）

**预估**：0.5 天

---

## 4. P3：工程化与论文材料

### 4.1 测试

- [x] `GeoUtil` 面积：正方形/三角形/带洞多边形与已知值对照
- [ ] `OverlapService`：相交、相离、包含、共边、带洞
- [ ] 权限：未登录 401、角色不符 403、农户越权访问他人地块 403
- [ ] 导入：同编号更新、缺失农户自动建档、非法坐标跳过
- [ ] 目标 30–50 个用例，生成 JaCoCo 覆盖率报告

### 4.2 数据库迁移

- [ ] 引入 Flyway，把 `schema.sql` 与后续索引变更纳入版本管理
- [ ] 不再手工执行 SQL 或直接导入 dump

### 4.3 接口文档

- [ ] 引入 springdoc-openapi，生成 Swagger UI
- [ ] 答辩现场可直接演示接口调试

### 4.4 一键部署

- [ ] 编写 `docker-compose.yml`（MySQL 8 + 应用）
- [ ] 提供 `.env.example`
- [ ] README 增加容器启动章节

### 4.5 日志

- [ ] logback 文件滚动（按天/大小）
- [ ] 请求 traceId，贯穿业务日志
- [ ] 关闭 MyBatis 控制台 SQL 日志

### 4.6 审计增强

- [ ] 用 AOP + `@Log` 注解自动记录操作日志
- [ ] 记录登录失败、导出、删除等敏感操作
- [ ] 日志参数脱敏（手机号、身份证）

### 4.7 前端规范

- [ ] 引入 ESLint + Prettier
- [ ] 统一接口错误处理与 loading 状态
- [ ] 表单必填校验与提交防重复

### 4.8 持续集成

- [ ] GitHub Actions：`mvn test` + `npm run build`
- [ ] 提交前自动检查

### 4.9 隐私保护

- [ ] `farmer.id_card` 加密或脱敏存储
- [ ] 列表与日志中的手机号打码
- [ ] 论文中增加“数据安全与隐私保护”小节

### 4.10 论文与答辩材料

- [ ] 算法章：球面 vs 平面 vs 投影面积在本地纬度带的误差对比
- [ ] 性能章：全量两两 vs STRtree，1k/5k/1 万数据集耗时折线图
- [ ] 测试章：功能用例表 + JMeter 并发 + 安全测试
- [ ] 演示脚本与录屏：农户提交异议 → 核查员处理 → 管理员看板
- [ ] 系统架构图、ER 图、用例图、时序图

---

## 5. 不建议做（容易翻车）

- 拆微服务、上 Kubernetes：与毕设规模不匹配，部署成本高
- 为了用 Redis 而缓存字典：收益小，增加运维复杂度
- 区块链存证、三维 GIS、倾斜摄影：工作量不可控
- 换 React/TypeScript 重写：时间成本高，收益有限
- 为两个状态引入 Flowable 等工作流引擎：过度设计

---

## 6. 建议排期（3 周）

| 周次 | 内容 |
| --- | --- |
| 第 1 周 | 1.1–1.4（GET 写库、STRtree、MultiPolygon、公式统一）；补 1.6–1.8；加 10 个核心测试 |
| 第 2 周 | 2.1–2.3（空间索引、统计 SQL、索引）；2.5–2.6（地图与包体）；用合成数据做性能对比 |
| 第 3 周 | 从 P2 选 1 个功能做完整（推荐 3.1 或 3.3）；写论文三章；录演示视频；整理答辩 PPT |

> 时间不足时的最小集合：**1.1 + 1.2 + 1.5 + 1.6 + 2.3 + 4.1**，足以消除答辩中最容易被追问的硬伤。

---

## 7. 提交规范建议

```text
feat: 新增批量派单功能
fix: 修复 GET /plots/overlaps 写库问题
perf: 重叠检测改用 STRtree
docs: 补充接口说明
test: 增加面积计算单元测试
chore: 升级依赖
```

- 一个提交只做一件事，提交信息说明“为什么”而不只是“改了什么”
- 合并前先本地跑通 `mvn test` 与 `npm run build`
