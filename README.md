# 基于 Spring Boot 3 的智慧社区居家养老互助服务系统

本仓库为本科计算机专业毕业设计完整工程与软件工程文档库，采用 **“B/S 管理后台（PC 端 + ECharts 态势感知大屏）+ 响应式轻量 Web（移动自适应 H5 + 长辈关怀模式）”** 架构，聚焦解决高龄老人数字鸿沟、志愿助老精准撮合、线下履约防作弊以及“时间银行”可持续代际互助等核心问题。

---

## 一、技术栈概览

| 层次 | 选型 | 说明 |
| :--- | :--- | :--- |
| 后端框架 | Spring Boot 3 (JDK 17) + MyBatis-Plus | 核心业务与持久层 |
| 安全鉴权 | Spring Security 6 + JWT + `@Sensitive` 动态脱敏 | 多角色 RBAC + 上下文脱敏 + 明文查阅审计 |
| 数据与缓存 | MySQL 8.0 + Redis 7 (Redisson) | 持久化、分布式并发锁与缓存 |
| 前端框架 | Vue 3 + Vite + Pinia + Vue Router | 单工程双端路由（`/admin/*` 与 `/m/*`） |
| UI 与可视化 | Element Plus + Vant 4 + ECharts 5 | PC 后台、移动适老化 H5、社区老龄态势大屏 |
| 工程与图表 | Docker Compose + PlantUML + Mermaid | 一键环境编排与代码化 UML 论文图表 |

---

## 二、目录结构

```text
smart-eldercare/
├── AGENTS.md                 # 项目开发宪章（技术栈锁定、业务红线、安全与文档规范）
├── README.md                 # 项目总览与毕业论文章节映射
├── docs/
│   ├── specs/                # SDD 核心规范文档（需求、架构、数据库、接口、任务清单）
│   │   ├── spec.md           # 软件需求规格说明书（SRS）
│   │   ├── architecture.md   # 系统总体架构与核心机制详细设计说明书
│   │   ├── database-schema.md# MySQL 8.0 数据库物理设计与 21 张表完整 DDL
│   │   ├── api-design.md     # RESTful API 接口契约与错误码规范
│   │   └── test-report.md    # 系统测试、高并发压测与推荐算法对比实验报告
│   └── diagrams/             # 标准 UML 与系统图表源码（PlantUML / Mermaid）
│       ├── 01-use-case-overall.puml
│       ├── 02-use-case-modules.puml
│       ├── 03-activity-order-lifecycle.puml
│       ├── 04-activity-timebank-transfer.puml
│       ├── 05-architecture.mmd
│       ├── 06-er-diagram.mmd
│       ├── 07-state-order.puml
│       ├── 08-sequence-grab-order.puml
│       ├── 09-sequence-timebank.puml
│       ├── 10-class-core.puml
│       └── README.md         # 图表索引与导出高清论文插图指南
│   └── thesis/               # 汕头大学任务书、开题报告(.docx/.md)与答辩应对手册
├── backend/                  # Spring Boot 3 后端工程（JDK 17 + Maven Wrapper）
├── frontend/                 # Vue 3 + Vite + TypeScript 双端路由前端工程（/admin/* 与 /m/*）
└── docker/                   # MySQL 8 / Redis 编排与 21 张表建库 SQL 脚本
```

---

## 三、工程文档与毕业论文章节映射

本项目严格按照标准软件工程生命周期推进，各阶段产出可直接服务于毕业论文写作：

| 毕业论文章节 | 对应工程文档与素材 | 产出阶段 |
| :--- | :--- | :--- |
| 第 2/3 章 系统需求分析 | `docs/specs/spec.md`、`01-use-case-overall.puml`、`02-use-case-modules.puml`、`03/04-activity-*.puml` | 第一步（✅ 已完成） |
| 第 4 章 系统总体与详细设计 | `docs/specs/architecture.md`、`database-schema.md`、`api-design.md`、`05~09` 架构/E-R/状态机/时序图 | 第二步（✅ 已完成） |
| 第 5 章 系统实现 | `backend/`、`frontend/`、`10-class-core.puml` 反向校准类图、系统运行截图 | 第三步（✅ 已完成） |
| 第 6 章 系统测试与性能分析 | `docs/specs/test-report.md`、13 项 JUnit 5 自动化用例、Redisson 50/100 并发压测与 4 组权重对比实验 | 第四步（✅ 已完成） |

---

## 四、本地快速启动与五类角色演示账号

1. **初始化数据库**（确保本机 MySQL 8.0 `3306` 与 Redis `6379` 已启动）：
   ```powershell
   Get-Content -Raw -Encoding UTF8 docker\sql\01-schema.sql | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p123456 --default-character-set=utf8mb4
   ```
2. **启动 Spring Boot 3 后端**（首次空库自动写入 105 名老人、22 名志愿者与 6 个月工单流水）：
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
3. **启动 Vue 3 双端前端**（浏览器访问 `http://localhost:5173`）：
   ```powershell
   cd frontend
   npm.cmd run dev
   ```
4. **内置演示账号（统一密码 `123456`，登录页支持一键填充）**：
   - `admin`：居委会管理员（PC 后台 + ECharts 态势大屏 + 强审计明文查阅 + 异常复核 + 权重调参）
   - `grid01`：第一网格员（本网格老人明文可见、跨网格自动脱敏）
   - `zhang_family`：子女 + 志愿者复合身份（代客下单 + 公海抢单 + 亲情转赠父母）
   - `vol01`：五星志愿者（公海抢单 + 模拟定位打卡 + 水印照片签出 + 驿站兑换）
   - `elder01`：自主登录老人（一键切换大字号高对比度“长辈关怀模式”2 步下单）
