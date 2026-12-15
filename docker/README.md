# 基础设施与数据库初始化说明

本目录同时兼容 **Docker Compose 一键编排** 与 **Windows 本机直装 MySQL 8.0 + Redis** 两种运行方式。

## 方式一：本机直装 MySQL 8.0 + Redis（当前环境推荐）

1. 确保本机 MySQL 8.0 (`127.0.0.1:3306`, 默认 `root / 123456`) 与 Redis (`127.0.0.1:6379`) 均处于运行状态。
2. 导入 21 张核心业务表结构：
   ```powershell
   Get-Content -Raw -Encoding UTF8 docker\sql\01-schema.sql | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p123456 --default-character-set=utf8mb4
   ```
3. 启动 Spring Boot 3 后端后，`DemoDataInitializer` 会自动检测空库并幂等写入完整演示数据（5 个体验账号、4 网格 12 楼栋、100+ 老人、20+ 志愿者、120+ 历史工单与水印示例图）。

## 方式二：Docker Compose 一键启动

```powershell
cd docker
docker compose up -d
```
