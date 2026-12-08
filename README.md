# 农村耕地确权土地面积核查系统（land-check）

> 基于地块拐点坐标（GeoJSON）自动核算耕地面积，与确权登记面积比对并标记异常、检测地块重叠冲突的 **WebGIS 全栈毕业设计项目**。
>
> 后续优化与答辩准备计划见 [TODO.md](TODO.md)；数据库审查与整改建议见 [docs/database/review.md](docs/database/review.md)。

- 后端：Spring Boot 3 + MyBatis-Plus + MySQL
- 前端：Vue 3 + Element Plus + Leaflet + ECharts
- 演示区域：辽宁省阜新蒙古族自治县太平镇（离线高德卫星切片）

---

## 一、项目简介

农村耕地确权登记后，常出现"证上面积"与"实测面积"不一致、相邻地块边界重叠等问题。本项目模拟县、镇两级自然资源部门的核查业务，提供从 **地块数据导入 → 面积自动核算 → 异常/重叠筛查 → 下发核查任务 → 实地核查回填 → 异议反馈处理 → 变更留痕** 的完整闭环，并以"一张图"方式直观呈现全镇耕地确权状况。

仓库内置一套可运行的演示数据（20 张表、122 个地块、2824 个拐点、20 户农户、12 条核查任务），可直接用于答辩演示。

---

## 二、功能一览

| 模块 | 主要能力 |
| --- | --- |
| 工作台 | 地块总数、总面积、异常/待实测/重叠数量、面积差异分布、村组对比、任务与反馈待办、近期动态 |
| 地块一张图 | Leaflet 加载离线卫星影像，按"一致 / 异常 / 待实测 / 重叠"四色渲染地块，支持村组、状态、关键字筛选，单击查看权属详情 |
| 地块管理 | 地块增删改查、拐点坐标录入、面积重算、权属材料上传、变更留痕（管理员 / 核查员） |
| 我的地块 | 农户查看本人名下地块、面积与核查结论，可发起异议反馈 |
| 批量导入与核算 | 上传 GeoJSON，自动解析拐点、核算面积、建立农户档案、按地块编号去重更新、导入后自动执行重叠检测，并记录导入批次 |
| 核查任务 | 任务创建、指派核查员、状态流转（PENDING / PROCESSING / DONE）、任务日志 |
| 核查记录 | 录入实测面积，系统重算差值/差异率、判定是否异常、回写地块状态并自动办结任务 |
| 台账导出 | 按筛选条件导出核查台账 Excel（含汇总页）；按村组生成核查报告（统计表 + 地图截图，浏览器打印/另存 PDF） |
| 异议反馈 | 农户提交异议工单（可附图），核查员/管理员回复与办结，工单状态全程可查 |
| 变更留痕 | 记录面积、权属、几何等变更前后的数据、原因、操作人与时间 |
| 通知公告 | 管理员发布/编辑/删除公告，登录页与系统内展示 |
| 系统管理 | 用户管理（含农户、核查员档案）、行政区划（省/市/县/镇/村五级）、数据字典、系统参数、操作日志 |
| 文件服务 | 统一上传接口，按业务类型/月份归档，静态映射 `/uploads/**` 访问 |

---

## 三、角色与权限

| 角色 | 代码 | 可见范围 |
| --- | --- | --- |
| 管理员 | `ADMIN` | 全部功能：用户、区划、字典、配置、公告、日志、地块、任务、核查、反馈、变更 |
| 核查员 | `INSPECTOR` | 地块管理、批量导入、任务、核查、反馈、变更、一张图；不能进入系统管理 |
| 农户 | `FARMER` | 工作台、一张图、我的地块、我的反馈、通知公告、个人中心；数据按 `farmer_id` 隔离 |

鉴权方式：登录成功后签发 JWT（HS256，默认 168 小时），前端在请求头携带 `Authorization: Bearer <token>`。后端通过拦截器校验令牌，并用 `@RequireRole` 注解做接口级角色控制；农户查询地块时自动追加本人过滤条件。

### 安全设计

- 密码使用 BCrypt 存储；连续 5 次登录失败锁定 15 分钟。
- JWT 携带 `token_version`，登出、改密、管理员重置密码或禁用账号后旧令牌立即失效。
- 上传文件同时校验扩展名与文件头，拦截改名绕过的非法文件。
- 未知异常只返回统一提示，详细堆栈写日志；CORS 默认仅允许本地开发端口。
- 数据库口令与 JWT 密钥放在 `config/local.properties`（已忽略）或环境变量中。

---

## 四、技术栈

| 层次 | 技术 | 说明 |
| --- | --- | --- |
| 后端框架 | Spring Boot 3.0.2 | Web、Validation、统一异常处理 |
| 持久层 | MyBatis-Plus 3.5.7 | 单表 CRUD、分页插件、逻辑删除字段 |
| 数据库 | MySQL 8.0 | `utf8mb4` / `utf8mb4_0900_ai_ci` |
| 安全 | JJWT 0.11.5 + spring-security-crypto | JWT 鉴权 + BCrypt 密码 |
| 空间计算 | JTS 1.19 (jts-core) | 多边形相交、面积、有效性修复 |
| 工具 | Lombok | 实体与构造注入简化 |
| 前端框架 | Vue 3.5 + Vue Router 4 | Composition API、Hash 路由、路由守卫 |
| UI | Element Plus 2.9 | 表格、表单、弹窗、抽屉等 |
| 地图 | Leaflet 1.9 | 离线 XYZ 瓦片、GeoJSON 图层 |
| 图表 | ECharts 5.5 | 工作台统计图 |
| 请求 | Axios 1.7 | 统一 `/api` 前缀、令牌注入、错误提示 |
| 构建 | Maven + Vite 5 | 前端产物输出到后端 `static` 目录 |

---

## 五、系统架构

```
┌───────────────────────────── 浏览器 ─────────────────────────────┐
│  Vue 3 SPA（Element Plus + Leaflet + ECharts）                    │
│  /login  /dashboard  /map  /plots  /tasks  /verify  /feedback …  │
└───────────────┬──────────────────────────────────────────────────┘
                │  HTTP /api/**（Bearer Token）
┌───────────────▼──────────────────────────────────────────────────┐
│  Spring Boot 3                                                    │
│  AuthInterceptor → Controller → Service → MyBatis-Plus Mapper     │
│  GeoUtil（球面面积）   OverlapService（JTS 重叠检测）              │
│  统一响应 Result{code,msg,data}   全局异常处理                     │
└───────────────┬───────────────────────────┬──────────────────────┘
                │                           │
        ┌───────▼────────┐          ┌───────▼────────┐
        │  MySQL 8       │          │  ./uploads     │
        │  land_check    │          │  附件/佐证材料  │
        │  20 张业务表    │          │  /uploads/**   │
        └────────────────┘          └────────────────┘
```

生产部署时，前端构建产物写入 `src/main/resources/static`，与后端一起打成可执行 Jar，由 Spring Boot 同时提供页面与接口。

---

## 六、目录结构

```
land-check/
├── pom.xml                              # Maven 构建，Spring Boot 3 + JTS + MyBatis-Plus
├── README.md / TODO.md                   # 项目说明与优化待办
├── .editorconfig / .gitattributes        # 编码、换行、缩进规范
├── .gitignore / .dockerignore            # 忽略构建产物、依赖与本地配置
├── docs/                                # 项目文档
│   ├── README.md                        # 文档索引
│   └── database/
│       ├── review.md                    # 数据库审查报告
│       └── land_check_backup_20261201.sql  # 演示库备份（建库建表 + 演示数据）
├── deploy/                              # 容器化部署
│   ├── Dockerfile                       # 前端构建 + 后端打包多阶段镜像
│   ├── docker-compose.yml               # MySQL 8 + 应用
│   └── README.md
├── scripts/                             # 数据初始化与切片下载脚本（Node.js）
│   ├── seed.js                          # 由 land.geojson 生成演示业务数据
│   └── download-tiles.js                # 下载高德卫星切片供离线地图使用
├── uploads/                             # 上传文件根目录（app.upload-path）
│   └── sample/                          # 演示用权属材料 txt
├── frontend/                            # Vue 3 前端工程
│   ├── index.html
│   ├── vite.config.js                   # 端口 5173，代理 /api、/uploads；构建输出到后端 static
│   ├── public/tiles/                    # 离线卫星切片（z=13~18）
│   └── src/
│       ├── api/index.js                 # Axios 封装与接口清单
│       ├── layout/MainLayout.vue        # 侧边栏、顶栏、角色菜单
│       ├── router/index.js              # 路由与角色守卫
│       ├── store/auth.js                # 登录态持久化
│       ├── utils/geo.js                 # 前端面积/坐标工具
│       ├── views/                       # 业务页面（Dashboard、MapView、PlotList…）
│       │   └── admin/                   # 系统管理页面（用户、区划、字典、配置、公告、日志）
│       └── components/                  # 地块详情抽屉、表单、核查、反馈弹窗
├── .github/workflows/ci.yml             # CI：后端编译/单测 + 前端构建
└── src/
    ├── main/java/com/land/landcheck/
    │   ├── LandCheckApplication.java
    │   ├── common/                      # Result、JwtUtil、AuthContext、BizException、RequireRole
    │   ├── config/                      # 拦截器、WebMvc、Jackson、MyBatis-Plus、全局异常
    │   ├── controller/                  # 17 个 REST 控制器
    │   ├── service/                     # 业务服务（地块、核查、重叠、仪表盘、文件…）
    │   ├── mapper/                      # MyBatis-Plus Mapper
    │   ├── entity/                      # 20 个实体
    │   ├── dto/                         # 请求对象
    │   └── util/                        # GeoUtil、CodeUtil
    ├── main/resources/
    │   ├── application.properties       # 数据源、JWT、上传路径等
    │   ├── db/schema.sql                # 建库建表脚本（20 张表）
    │   ├── db/migration/                # V2 迁移与 U2 回滚脚本
    │   └── static/                      # 前端构建产物（含 tiles），随 Jar 发布
    └── test/java/com/land/landcheck/util/GeoUtilTest.java  # 面积/坐标工具单测
```

---

## 七、数据库设计（20 张表）

| 分组 | 表名 | 说明 |
| --- | --- | --- |
| 账号 | `sys_user` | 系统用户（ADMIN / INSPECTOR / FARMER），BCrypt 密码 |
| 档案 | `farmer` | 农户档案，关联账号、村组、区划 |
| 档案 | `inspector` | 核查员档案，所属单位、职务 |
| 区划 | `region` | 省/市/县/镇/村五级行政区划 |
| 地块 | `plot` | 确权地块主表：确权面积、实测面积、差值、差异率、状态、GeoJSON、中心点 |
| 地块 | `plot_vertex` | 地块拐点坐标（按序号存储） |
| 地块 | `plot_attachment` | 权属及佐证材料 |
| 核查 | `verify_task` | 核查任务（例行 / 异议 / 变更），状态与计划日期 |
| 核查 | `verify_task_log` | 任务流转日志 |
| 核查 | `verify_record` | 核查记录：实测面积、差值、差异率、结论 |
| 核查 | `area_check_batch` | GeoJSON 批量导入批次与处理统计 |
| 异议 | `feedback_ticket` | 异议工单（待处理 / 处理中 / 已完成 / 驳回） |
| 异议 | `feedback_reply` | 工单回复 |
| 留痕 | `plot_change` | 地块变更前后快照、原因、操作人 |
| 文件 | `file_info` | 上传文件元数据 |
| 公告 | `notice` | 通知公告 |
| 系统 | `sys_config` | 系统参数（面积容差、地图中心、系统名称等） |
| 系统 | `sys_log` | 操作日志 |
| 系统 | `dict_type` / `dict_item` | 数据字典类型与字典项 |

主要关联：`plot.farmer_id → farmer.id`、`plot.region_id → region.id`、`verify_task.plot_id → plot.id`、`verify_record.task_id → verify_task.id`、`plot_vertex.plot_id → plot.id`。地块采用 `is_deleted` 逻辑删除。

---

## 八、快速开始

### 8.1 环境要求

| 组件 | 版本 |
| --- | --- |
| JDK | 17 或以上（pom 中 `java.version=21`，编译级别 17） |
| Maven | 3.8+ |
| MySQL | 8.0+（需支持 `utf8mb4_0900_ai_ci`） |
| Node.js | 18+（Vite 5 要求），npm 9+ |

### 8.2 初始化数据库

方式一：直接导入仓库内的演示备份（推荐，含建库、建表与演示数据）

```bash
mysql -uroot -p < docs/database/land_check_backup_20261201.sql
```

方式二：只建结构，数据另行生成

```bash
mysql -uroot -p < src/main/resources/db/schema.sql
```

> 备份文件内已包含 `CREATE DATABASE land_check` 与 `USE land_check`，无需手动建库。
>
> 已有数据库升级：按顺序执行 `src/main/resources/db/migration` 下的 `V2`、`V3`、`V4` 脚本（唯一约束、查询索引、中心点索引、登录安全字段），回滚脚本为同目录 `U2`–`U4`。

### 8.3 配置并启动后端

复制本地配置模板并填写真实值（`config/local.properties` 已被 `.gitignore` 忽略）：

```bash
cp config/local.properties.example config/local.properties
```

```properties
# config/local.properties
spring.datasource.password=你的MySQL密码
app.jwt-secret=至少32位的随机字符串
```

也可以直接用环境变量覆盖：

```bash
DB_PASSWORD=你的MySQL密码 JWT_SECRET=至少32位的随机字符串 mvn spring-boot:run
```

> `application.properties` 只保留 `${DB_PASSWORD:}`、`${JWT_SECRET:}` 占位与环境默认值，不再包含真实口令；部署时请通过环境变量或本地配置文件注入。

启动：

```bash
mvn spring-boot:run
# 或
mvn clean package -DskipTests
java -jar target/land-check-0.0.1-SNAPSHOT.jar
```

后端默认端口 **8080**。若 `src/main/resources/static` 中已有构建产物，直接访问 <http://localhost:8080> 即可打开系统。

### 8.4 前端开发模式

```bash
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>。Vite 已配置代理：`/api` 与 `/uploads` 转发到 `http://127.0.0.1:8080`。

### 8.5 生产打包（前后端一体）

```bash
cd frontend
npm run build          # 输出到 ../src/main/resources/static（含 public/tiles 切片）

cd ..
mvn clean package -DskipTests
java -jar target/land-check-0.0.1-SNAPSHOT.jar
```

> `vite.config.js` 中 `emptyOutDir: true` 会清空 `static` 目录，但 `frontend/public/tiles` 会在构建时一并复制过去，离线地图不受影响。

### 8.6 演示账号

所有演示账号密码统一为 **`123456`**（BCrypt 加密存储）。

| 角色 | 账号来源 | 账号 |
| --- | --- | --- |
| 管理员 | 备份 SQL | `赵建国` |
| 管理员 | `scripts/seed.js` | `admin` |
| 核查员 | 备份 SQL | `刘志强`、`王海燕` |
| 核查员 | `scripts/seed.js` | `inspector01`、`inspector02` |
| 农户 | 备份 SQL | `周守田`、`张福生` 等 20 人 |
| 农户 | `scripts/seed.js` | `farmer01` ~ `farmer20` |

> 仓库内备份 SQL 的 `username` 字段为姓名，因此登录名就是姓名；若用 `scripts/seed.js` 初始化，则使用 `admin` / `inspector01` / `farmer01` 这类账号。以 `sys_user` 表实际数据为准。

---

### 8.7 Docker 一键部署

```bash
cd deploy
docker compose up -d --build
```

首次启动会自动执行 `src/main/resources/db/schema.sql` 建库建表，应用默认映射 8080 端口；数据库口令、JWT 密钥等通过环境变量覆盖，详见 [deploy/README.md](deploy/README.md)。

## 九、配置说明

### 9.1 应用参数（application.properties）

| 参数 | 默认值 | 说明 |
| --- | --- | --- |
| `server.port` | 8080 | 服务端口 |
| `spring.datasource.*` | 127.0.0.1:3306/land_check | 数据源（时区 Asia/Shanghai） |
| `spring.servlet.multipart.max-file-size` | 50MB | 单文件上限 |
| `spring.servlet.multipart.max-request-size` | 100MB | 单次请求上限 |
| `app.upload-path` | ./uploads | 附件存储根目录，映射为 `/uploads/**` |
| `app.jwt-secret` | 演示密钥 | **生产环境务必更换** |
| `app.jwt-expire-hours` | 168 | 令牌有效期（小时） |
| `mybatis-plus.configuration.log-impl` | StdOutImpl | 控制台打印 SQL，生产可关闭 |

### 9.2 业务参数（sys_config 表）

| 键 | 默认值 | 作用 |
| --- | --- | --- |
| `area_diff_threshold` | 3 | 面积差异容差（%），差异率绝对值超过即判为异常 |
| `system_name` | 农村耕地确权土地面积核查系统 | 系统标题 |
| `map_center` | 121.1959,42.2733 | 地图默认中心（太平镇） |
| `map_zoom` | 15 | 地图默认缩放级别 |
| `upload_max_size` | 20 | 附件大小提示（MB） |
| `import_area_unit` | 亩 | 面积统一单位 |

管理员可在「系统配置」页面在线修改；`area_diff_threshold` 会被面积核算与核查判定实时读取。

---

## 十、接口概览

统一响应格式：`{ "code": 200, "msg": "success", "data": ... }`，异常由全局处理器转换为对应 `code` 与提示语。

| 模块 | 方法与路径 | 说明 |
| --- | --- | --- |
| 认证 | `POST /api/auth/login` | 登录，返回 token 与用户信息 |
| 认证 | `GET /api/auth/info`、`PUT /api/auth/profile`、`PUT /api/auth/password` | 当前用户信息、资料、改密 |
| 公共 | `GET /api/public/configs`、`/notices`、`/health` | 登录前可访问的配置、公告、健康检查 |
| 工作台 | `GET /api/dashboard` | 首页统计与图表数据 |
| 地块 | `GET /api/plots`、`GET /api/plots/map`、`GET /api/plots/{id}` | 分页、地图数据（支持 minLng/minLat/maxLng/maxLat 视口过滤）、详情 |
| 地块 | `POST /api/plots`、`PUT /api/plots/{id}`、`DELETE /api/plots/{id}` | 新增、修改、逻辑删除 |
| 地块 | `POST /api/plots/import` | 上传 GeoJSON 同步导入并自动核算 |
| 地块 | `POST /api/plots/import/async`、`GET /api/plots/import/tasks/{taskId}` | 异步导入任务与进度查询 |
| 地块 | `POST /api/plots/{id}/recalc` | 按拐点重新核算面积 |
| 地块 | `POST /api/plots/calc-area` | 按拐点文本预览面积（后端统一口径） |
| 地块 | `GET/POST /api/plots/{id}/attachments`、`DELETE /api/plots/attachments/{id}` | 权属材料 |
| 重叠 | `GET /api/plots/overlaps`、`POST /api/plots/detect-overlaps` | 只读查询已标记冲突 / 执行 JTS 重叠检测 |
| 任务 | `GET/POST /api/tasks`、`GET /api/tasks/{id}`、`PUT /api/tasks/{id}/status`、`GET /api/tasks/{id}/logs` | 任务与流转日志 |
| 核查 | `GET/POST /api/verify-records` | 核查记录查询与提交 |
| 导出 | `GET /api/export/ledger`、`GET /api/export/village-report` | 核查台账数据、村级报告统计（写审计日志） |
| 反馈 | `GET/POST /api/feedback`、`GET /api/feedback/{id}`、`POST /api/feedback/{id}/reply`、`PUT /api/feedback/{id}/handle` | 异议工单 |
| 变更 | `GET /api/changes` | 变更留痕分页 |
| 导入批次 | `GET /api/batches` | 批量导入记录 |
| 文件 | `POST /api/files/upload` | 通用上传 |
| 基础数据 | `GET /api/common/*` | 区划树、村组、字典、地类、配置、公告 |
| 用户 | `/api/users`、`/api/farmers`、`/api/inspectors` | 用户与档案管理（ADMIN） |
| 系统 | `/api/regions`、`/api/dicts`、`/api/configs`、`/api/notices`、`/api/logs` | 系统管理 |

---

## 十一、核心业务规则

### 1. 面积核算

- 面积按**球面多边形公式**计算（`GeoUtil.areaMu`），避免直接使用平面坐标产生的误差；单位为**亩**，`1 亩 = 666.6667 ㎡`。
- 新建 / 编辑 / 重新核算 / GeoJSON 导入时，都以拐点坐标重新计算实测面积，并同步生成中心点、GeoJSON、拐点表。
- 确权面积为空时，默认以实测面积作为确权面积；差异率 = (实测 − 确权) / 确权 × 100%。

### 2. 异常判定

- `|差异率| > area_diff_threshold`（默认 3%）即标记为 `ABNORMAL`，否则 `NORMAL`；从未实测的地块为 `UNMEASURED`。
- 判定结果同时写入地块主表与核查记录。

### 3. 重叠检测

- 使用 JTS 计算地块多边形相交面积（坐标视为经纬度，按纬度余弦换算为平方米）。
- 过滤规则：重叠面积 < 5 ㎡ **且** 占较小地块比例 < 0.2% 时忽略。
- 检测结果写入 `plot.overlap_flag` 与 `overlap_info`（含对方地块编号、权属人、重叠面积与占比），并返回冲突地块对列表。

### 4. 核查流程

1. 创建核查任务（例行 / 异议 / 变更）并指派核查员；
2. 现场核查后在「核查记录」录入实测面积与结论；
3. 系统重算差值、差异率，判定异常，回写地块状态，并将任务置为 `DONE`；
4. 全过程写入任务日志与系统操作日志。

### 5. 变更留痕与删除

- 地块的面积、权属、几何等变更会写入 `plot_change`，保存变更前后 JSON 快照、原因与操作人；
- 地块删除为逻辑删除（`is_deleted=1`），历史核查与留痕数据保留。

### 6. 批量导入约定

- 支持 `FeatureCollection`，几何类型支持 `Polygon`（含内环/洞）与 `MultiPolygon`，完整保留边界结构；
- 属性字段兼容 `plot_id`/`plotCode`/`code`、`owner_name`/`ownerName`、`village_group`/`villageGroup`、`land_type`、`confirm_area`；
- 地块编号重复时**更新**而非新建；编号冲突自动追加 `-2`、`-3` 后缀；
- 权属人不存在时自动创建农户档案；
- 导入完成后自动执行重叠检测，并生成导入批次统计（解析/新增/更新/异常/跳过）。

### 7. 性能设计

- **重叠检测**：JTS `STRtree` 空间索引先筛包围盒候选，再精确求交；只更新标记变化的地块。
- **工作台**：总览、村组、地类、月度趋势、工单状态全部 SQL 聚合，最近记录按 id 批量回查，避免全表加载与 N+1。
- **导入**：GeoJSON 导入提供异步任务（独立线程池 + 轮询），批量预加载地块/农户/村组；失败明细可导出 CSV。
- **地图**：Leaflet Canvas 渲染、按视口增量加载、低缩放级别 Douglas-Peucker 抽稀、关键字防抖。
- **前端**：Element Plus 按需引入、ECharts 模块化注册；构建后首屏 JS 约 570KB（gzip 192KB）。
- **数据库**：高频查询已补索引，一对一档案已加唯一约束。

---

## 十二、离线卫星切片

- 系统默认使用**本地离线瓦片** `/tiles/{z}/{x}/{y}.jpg`（高德卫星 style=6，GCJ-02，z=13~18），存放在 `frontend/public/tiles`，构建时复制到后端 `static/tiles`。
- 如需更换区域或补充层级，可编辑 `scripts/download-tiles.js` 中的 `bbox`、`zooms`，在该目录执行：

```bash
cd scripts
npm install
node download-tiles.js
```

- 地块坐标与瓦片同为 GCJ-02，无需额外纠偏；若使用天地图、OSM 等其他底图，需自行处理坐标系差异。

---

## 十三、辅助脚本（scripts/）

| 脚本 | 用途 | 注意 |
| --- | --- | --- |
| `seed.js` | 读取 `D:/毕设/land.geojson`，生成区划、账号、农户、地块、任务、核查、反馈等演示数据 | 脚本内 GeoJSON 路径为硬编码；数据库口令从 `DB_PASSWORD` 环境变量读取；会写入 `land_check` 库 |
| `download-tiles.js` | 按 bbox 下载 z13~z18 高德卫星切片到 `frontend/public/tiles` | 需要外网，失败自动重试 |

```bash
cd scripts
npm install
node seed.js
```

---

## 十四、常见问题

**Q1：启动报数据库连接失败或时区错误？**
检查 MySQL 是否启动、`land_check` 库是否存在、账号密码是否与 `application.properties` 一致；连接串需保留 `serverTimezone=Asia/Shanghai`。

**Q2：登录提示"账号不存在或已被禁用"？**
确认导入的是哪份数据：备份 SQL 的登录名是中文姓名，`seed.js` 生成的是 `admin` / `inspector01` / `farmer01` 等；也可在 `sys_user` 表直接核对 `username` 与 `status`。

**Q3：前端请求 404 / 跨域？**
开发模式请通过 `http://localhost:5173` 访问并确认 Vite 代理指向 8080；生产模式确认前端已构建到 `src/main/resources/static` 且后端已重启。

**Q4：地图空白或瓦片 404？**
检查 `static/tiles`（或 `frontend/public/tiles`）是否存在对应层级目录；缺失时运行 `scripts/download-tiles.js`，或临时改用在线底图。

**Q5：导入 GeoJSON 提示几何类型不支持？**
请使用 `Polygon`（可带内环）或 `MultiPolygon`，坐标顺序为 `[经度, 纬度]`，首尾点可不闭合（系统自动闭合），且至少 3 个拐点。

**Q6：上传附件失败？**
确认扩展名在白名单内（jpg/jpeg/png/gif/bmp/webp/pdf/doc/docx/xls/xlsx/txt/zip/geojson/json/csv），且不超过 50MB；确认 `app.upload-path` 目录可写。

**Q7：端口被占用？**
修改 `server.port` 或前端 `vite.config.js` 的代理目标；开发端口在 `server.port`（默认 5173）。

---

## 十五、说明

- 本项目为本科毕业设计作品，演示数据（姓名、电话、地块、坐标）均为虚构，仅用于功能展示。
- 面积容差、系统名称、地图中心等参数可在「系统配置」中调整，无需改代码。
- 生产部署前请务必修改 `app.jwt-secret`、数据库口令，并关闭 MyBatis-Plus 的 SQL 控制台日志。
