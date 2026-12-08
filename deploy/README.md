# 部署说明

## 前置条件

- 安装 Docker Desktop（Windows/macOS）或 Docker Engine + Compose v2
- 本机 8080、3306 端口未被占用

## 一键启动

```bash
cd deploy
docker compose up -d --build
```

- 应用：<http://localhost:8080>
- 首次启动时 MySQL 会自动执行 `src/main/resources/db/schema.sql`，创建 20 张表（不含演示数据）。
- 如需演示数据，取消 `docker-compose.yml` 中 `02-data.sql` 的注释后重建数据库（或手动导入，见下）。

## 环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | `landcheck123` | MySQL root 口令，同时注入应用数据源 |
| `APP_JWT_SECRET` | `change-me-in-production` | JWT 签名密钥，生产环境必须修改 |

```bash
MYSQL_ROOT_PASSWORD=your-db-pass APP_JWT_SECRET=your-long-secret docker compose up -d --build
```

## 导入演示数据

```bash
# Linux / macOS
docker compose exec -T mysql mysql -uroot -plandcheck123 < ../docs/database/land_check_backup_20261201.sql

# Windows PowerShell
Get-Content ../docs/database/land_check_backup_20261201.sql -Raw |
  docker compose exec -T mysql mysql -uroot -plandcheck123
```

备份文件包含 `CREATE DATABASE land_check` 与 `USE land_check`，可直接导入。

## 常用命令

```bash
docker compose logs -f app      # 查看应用日志
docker compose down             # 停止
docker compose down -v          # 停止并清空数据库/上传文件
```

## 说明

- 当前开发机未安装 Docker，本目录的镜像与编排文件未做实际构建验证；首次运行请留意镜像拉取与端口冲突。
- 生产环境建议：使用独立 MySQL、限制 3306 对外暴露、将上传目录挂载到持久化存储、通过反向代理启用 HTTPS。
