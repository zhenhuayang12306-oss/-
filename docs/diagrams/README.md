# 系统 UML 与架构图表源码目录

本目录存放毕业论文及软件工程设计全周期的**代码化图表源码**（PlantUML `.puml` 与 Mermaid `.mmd`），确保图表随代码演进可持续校准、无失真导出。

---

## 一、图表索引与毕业论文章节映射

| 编号 | 文件名 | 图表类型 | 产出阶段 | 对应论文章节 | 状态 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 01 | `01-use-case-overall.puml` | 系统总体 UML 用例图（5 类 Actor） | 第一步（需求分析） | 第 2/3 章 需求分析 | ✅ 已生成 |
| 02 | `02-use-case-modules.puml` | 核心模块细化用例图（含 Include/Extend） | 第一步（需求分析） | 第 2/3 章 需求分析 | ✅ 已生成 |
| 03 | `03-activity-order-lifecycle.puml` | 助老工单全生命周期四泳道活动图 | 第一步（需求分析） | 第 2/3 章 需求分析 | ✅ 已生成 |
| 04 | `04-activity-timebank-transfer.puml` | 时间银行代际转赠与物资核销活动图 | 第一步（需求分析） | 第 2/3 章 需求分析 | ✅ 已生成 |
| 05 | `05-architecture.mmd` | 系统总体分层技术架构图 | 第二步（系统设计） | 第 4 章 系统设计 | ✅ 已生成 |
| 06 | `06-er-diagram.mmd` | 数据库概念结构 E-R 图（覆盖 21 张核心表） | 第二步（系统设计） | 第 4 章 数据库设计 | ✅ 已生成 |
| 07 | `07-state-order.puml` | 工单全生命周期 UML 状态机图（8 状态闭环） | 第二步（系统设计） | 第 4 章 详细设计 | ✅ 已生成 |
| 08 | `08-sequence-grab-order.puml` | 高并发公海抢单（Redisson 锁 + 事务外层控制）时序图 | 第二步（系统设计） | 第 4 章 详细设计 | ✅ 已生成 |
| 09 | `09-sequence-timebank.puml` | 时间币结算与亲情转赠时序图 | 第二步（系统设计） | 第 4 章 详细设计 | ✅ 已生成 |
| 10 | `10-class-core.puml` | 核心领域 UML 类图（源码反向校准） | 第三步（编码校准） | 第 4/5 章 实现定稿 | ✅ 已生成 |
| 11 | `11-swimlane-system-flow.html` | 全局跨角色业务泳道流程图（纯离线印刷版 HTML/SVG） | 双岗治理校准 | 第 3/5 章 流程展示 | ✅ 已同步 |
| 12 | `12-flowchart-risk-timebank.html` | 异常风控、双岗复核与时间银行结算决策流程图（HTML/SVG） | 双岗治理校准 | 第 4/5 章 风控结算 | ✅ 已同步 |

---

## 二、如何导出 300 DPI 高清图片插入 Word 论文

所有 `.puml` 文件均已内置 `skinparam dpi 300` 与 `Microsoft YaHei` 中文字体配置，导出即可达到高校论文打印级清晰度：

1. **方式一：VS Code 插件一键导出（推荐）**
   - 安装 VS Code 扩展 `PlantUML`（jebbs.plantuml）。
   - 打开任意 `.puml` 文件，按 `Alt + D` 实时预览；右键选择 **“导出当前图表（Export Current Diagram）”** → 选择 **PNG** 或 **SVG**（Word 2019+/WPS 均支持 SVG 矢量无损缩放）。
2. **方式二：IntelliJ IDEA 插件**
   - 安装 `PlantUML Integration` 插件，打开 `.puml` 文件右侧即刻渲染，点击工具栏保存图标导出 PNG/SVG。
3. **方式三：在线渲染服务器**
   - 将 `.puml` 文件内容粘贴至官方 [PlantUML Online Server](https://www.plantuml.com/plantuml/uml/) 即可直接下载 PNG/SVG。

---

## 三、如何导出 Mermaid 图表（`.mmd`）为高清矢量图

针对 `05-architecture.mmd` 与 `06-er-diagram.mmd`，推荐使用以下任一方式无损导出 SVG 或高清 PNG 插入论文：

1. **方式一：VS Code 扩展预览与导出（推荐）**
   - 安装 VS Code 扩展 `Markdown Preview Mermaid Support` 或 `Mermaid Chart`，打开 `.mmd` 文件实时预览并导出 SVG/PNG。
2. **方式二：Mermaid Live Editor**
   - 将 `.mmd` 源码粘贴至 [Mermaid Live Editor](https://mermaid.live/)，点击右上角 **Actions → Download SVG**（Word 2019+/WPS 无损矢量插图首选）或 **Download PNG**。
3. **方式三：命令行批量导出**
   - 具备 Node 环境时可执行 `npx.cmd -y @mermaid-js/mermaid-cli -i docs/diagrams/05-architecture.mmd -o 05-architecture.svg` 一键生成矢量图。
