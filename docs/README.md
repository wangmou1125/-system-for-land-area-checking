# 文档索引

| 文档 | 说明 |
| --- | --- |
| [项目说明](../README.md) | 功能、架构、启动方式、接口与业务规则 |
| [优化待办](../TODO.md) | 按 P0/P1/P2 整理的整改清单与排期 |
| [数据库审查](database/review.md) | 表结构问题、DDL 建议、整改状态 |
| [数据库备份](database/land_check_backup_20261201.sql) | 20 张表 + 演示数据（建库建表脚本） |
| [部署说明](../deploy/README.md) | Docker Compose 一键部署与环境变量 |

## 约定

- 数据库结构变更：修改 [schema.sql](../src/main/resources/db/schema.sql)，并在 [db/migration](../src/main/resources/db/migration) 增加 `V{n}__xxx.sql` 与对应 `U{n}__xxx_rollback.sql`。
- 文档统一放在 `docs/`，按主题分目录；截图等静态资源放 `docs/assets/`。
- 提交信息遵循 `feat/fix/docs/test/chore` 前缀。
