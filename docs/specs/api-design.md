# RESTful API 接口契约设计说明书

**项目名称**：基于 Spring Boot 3 的智慧社区居家养老互助服务系统  
**文档版本**：v1.0（接口契约基线）  
**基础路径**：`/api/v1`  
**对应论文章节**：第 4 章 系统总体与详细设计（4.4 接口设计）

---

## 1. 接口全局规范

### 1.1 通信协议与鉴权头
- **数据格式**：请求与响应除文件上传（`multipart/form-data`）外，均采用 `application/json;charset=UTF-8`。
- **身份认证**：除 `/api/v1/auth/login`、静态水印资源 `/uploads/**`、OpenAPI 文档 `/v3/api-docs/**` & `/swagger-ui/**` 及健康探针 `/actuator/health` & `/actuator/info` 外，所有接口须在 HTTP Header 携带无状态 JWT 令牌：
  ```http
  Authorization: Bearer <accessToken>
  ```
- **时间格式**：统一采用 `yyyy-MM-dd HH:mm:ss`（东八区 `Asia/Shanghai`）。

### 1.2 统一响应体 `Result<T>` 与分页结构 `PageResult<T>`

```json
{
  "code": 200,
  "message": "操作成功",
  "data": { },
  "timestamp": "2026-12-14 14:30:00",
  "traceId": "a1b2c3d4e5f6"
}
```

分页接口 `data` 结构统一为：
```json
{
  "total": 128,
  "pageNum": 1,
  "pageSize": 10,
  "records": []
}
```

### 1.3 全局业务错误码规范

| 错误码 | HTTP 状态码 | 标识常量 | 业务含义与前端处理建议 |
| :---: | :---: | :--- | :--- |
| `200` | 200 | `SUCCESS` | 请求成功 |
| `40001` | 400 | `PARAM_INVALID` | 参数校验不通过（返回具体字段错误明细） |
| `40101` | 401 | `UNAUTHORIZED` | 未登录或 Token 缺失，跳转登录页 |
| `40102` | 401 | `TOKEN_EXPIRED` | JWT 已过期或在黑名单中，清理登录态并重新登录 |
| `40103` | 401 | `BAD_CREDENTIALS` | 用户名/手机号或密码错误，或账号已被禁用 |
| `40301` | 403 | `ACCESS_DENIED` | 角色或按钮权限不足（Spring Security `@PreAuthorize` 拦截） |
| `40302` | 403 | `GRID_SCOPE_DENIED` | 网格员越权操作非本网格数据 |
| `40401` | 404 | `RESOURCE_NOT_FOUND` | 老人档案、工单、物资或用户不存在 |
| `40901` | 409 | `ORDER_ALREADY_GRABBED` | 公海抢单并发冲突：“该工单已被其他志愿者认领” |
| `40902` | 409 | `OPTIMISTIC_LOCK_CONFLICT` | 账务或状态并发修改冲突（重试后仍失败），提示用户刷新重试 |
| `40903` | 409 | `ITEM_STOCK_INSUFFICIENT` | 爱心驿站物资库存不足（防超卖拦截） |
| `42201` | 422 | `BALANCE_INSUFFICIENT` | 公益补贴 + 可用时间币不足，阻断下单并引导亲情转赠 |
| `42202` | 422 | `ACTIVE_ORDER_LIMIT` | 志愿者在途工单数已达上限（默认 3 单），禁止囤单 |
| `42203` | 422 | `FAMILY_BIND_INVALID` | 未建立有效亲情绑定关系，禁止代客下单或代际转赠 |
| `42204` | 422 | `ORDER_STATUS_INVALID` | 当前工单状态不允许执行此流转动作（如已接单后不可直接撤单） |
| `42901` | 429 | `TOO_MANY_REQUESTS` | Redis AOP 限流或防重复提交拦截（登录 IP 限流、下单/转赠/兑换短窗防抖） |
| `42205` | 422 | `WEIGHT_SUM_INVALID` | 推荐派单 4 项权重之和不等于 1.0 |
| `42206` | 422 | `VERIFY_CODE_INVALID` | 8 位核销码不存在或已核销/已取消 |
| `50000` | 500 | `INTERNAL_ERROR` | 服务器内部异常（隐藏底层堆栈，仅返回 `traceId`） |

---

## 2. 分模块接口清单与核心契约

### 2.1 模块一：认证鉴权与 RBAC 管理

| 方法 | 路径 | 权限要求 | 功能说明 |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/login` | 匿名公开 | 账号/手机号 + 密码登录，签发 JWT 及返回多角色与菜单权限 |
| `POST` | `/api/v1/auth/logout` | 已登录 | 退出登录，将当前 JWT 的 `jti` 写入 Redis 黑名单 |
| `GET` | `/api/v1/auth/me` | 已登录 | 获取当前用户信息、角色列表、权限码、网格信息、长辈模式状态 |
| `PATCH` | `/api/v1/auth/me/care-mode` | 已登录 | 切换并持久化长辈关怀模式偏好（`elderCareMode: true/false`） |
| `GET` | `/api/v1/admin/users` | `ROLE_ADMIN` | 分页查询系统用户与所拥有的复合角色 |
| `POST` | `/api/v1/admin/users` | `ROLE_ADMIN` | 新增后台/网格员/志愿者用户并分配多角色 |
| `PUT` | `/api/v1/admin/users/{id}/roles` | `ROLE_ADMIN` | 为用户调整复合角色（例如为子女追加志愿者角色） |
| `GET` | `/api/v1/admin/roles` | `ROLE_ADMIN` | 查询角色列表及已分配权限树 |
| `PUT` | `/api/v1/admin/roles/{id}/permissions` | `ROLE_ADMIN` | 为角色重新分配菜单与按钮权限 |

**示例：`POST /api/v1/auth/login` 响应**
```json
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "expiresIn": 86400,
    "user": {
      "id": 102,
      "username": "zhang_family",
      "realName": "张伟",
      "roles": ["ROLE_FAMILY", "ROLE_VOLUNTEER"],
      "permissions": ["order:create:family", "order:grab", "timebank:transfer"],
      "gridId": 1,
      "elderCareMode": false
    }
  }
}
```

---

### 2.2 模块二：社区网格、服务类目与动态参数配置

| 方法 | 路径 | 权限要求 | 功能说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/grids` | 已登录 | 查询社区网格列表及下属楼栋经纬度（供下单地址选择与演示模拟定位） |
| `POST` | `/api/v1/admin/grids` | `ROLE_ADMIN` | 新增/编辑社区网格及中心坐标 |
| `POST` | `/api/v1/admin/buildings` | `ROLE_ADMIN` | 新增/编辑楼栋及精确经纬度 |
| `GET` | `/api/v1/categories` | 已登录 | 获取启用中的助老服务类目（含 `isHomeShortcut` 标记的四大高频金刚区） |
| `PUT` | `/api/v1/admin/categories/{id}` | `ROLE_ADMIN` | 维护服务类目基准时长、难度系数与技能要求 |
| `GET` | `/api/v1/admin/configs` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | 按分组查询系统动态参数（推荐权重、风控阈值、补贴规则） |
| `PUT` | `/api/v1/admin/configs/dispatch-weights` | `ROLE_ADMIN` | 动态调整推荐派单权重 $(w_1, w_2, w_3, w_4)$（强校验和为 1.0 并刷新缓存） |
| `PUT` | `/api/v1/admin/configs/batch` | `ROLE_ADMIN` | 批量更新围栏半径、异常时长阈值与月度公益补贴标准 |

---

### 2.3 模块三：老人健康档案、亲情绑定与明文审计

| 方法 | 路径 | 权限要求 | 脱敏策略 | 功能说明 |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/elders` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | — | 网格员/管理员为老人建档（支持无手机老人），同步初始化时间银行账户与首月补贴 |
| `GET` | `/api/v1/elders` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | 管理员默认脱敏；网格员本网格电话/门牌明文、跨网格脱敏 | 分页检索老人健康档案（支持按网格、独居、失能等级筛选） |
| `GET` | `/api/v1/elders/{id}` | 已登录（本人/已绑定子女/网格员/管理员） | 按 `@Sensitive` 分级矩阵执行 | 查询老人档案详情与时间账户概览 |
| `POST` | `/api/v1/elders/{id}/unmask` | `ROLE_ADMIN` | **强制写审计日志后返回全明文** | 居委会管理员填写事由申请查阅老龄敏感明文 |
| `POST` | `/api/v1/elders/{id}/claim` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | — | 无手机老人后续绑定手机号认领登录账号（回填 `user_id`，零迁移继承账本） |
| `POST` | `/api/v1/family-binds` | `ROLE_FAMILY` | — | 子女提交父母绑定申请（输入老人姓名 + 身份证后四位或提交网格员审核） |
| `GET` | `/api/v1/family-binds/my-elders` | `ROLE_FAMILY` | 已绑定父母电话/门牌明文 | 查询本人已绑定的父母列表（用于代客下单与亲情转赠切换） |
| `PUT` | `/api/v1/admin/family-binds/{id}/audit` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | — | 审核待审批的亲情绑定申请（通过/驳回） |
| `GET` | `/api/v1/admin/audit-logs/sensitive` | `ROLE_ADMIN` | — | 分页查询敏感健康数据明文查阅审计日志 |

**示例：`POST /api/v1/elders/{id}/unmask` 请求与响应**
```json
// Request
{
  "reason": "核实独居失能老人季度入户走访紧急联系地址与慢病用药情况",
  "fields": ["idCard", "phone", "roomNo", "chronicDiseases"]
}

// Response
{
  "code": 200,
  "message": "明文查阅已记录审计日志",
  "data": {
    "id": 15,
    "name": "张建国",
    "idCard": "320102194205181234",
    "phone": "13812345678",
    "gridName": "阳光社区第一网格",
    "buildingName": "3号楼",
    "roomNo": "2单元502室",
    "chronicDiseases": "高血压二级、糖尿病，日常需低盐低糖配餐",
    "auditLogId": 9012
  }
}
```

---

### 2.4 模块四：助老工单提报、公海抢单与智能推荐派单

| 方法 | 路径 | 权限要求 | 脱敏策略 | 功能说明 |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/orders` | `ROLE_ELDER`, `ROLE_FAMILY`, `ROLE_GRID_WORKER`, `ROLE_ADMIN` | — | 三渠道统一提报工单（自动按 `orderChannel` 校验亲情绑定或网格权限，优先冻结公益补贴、不足冻结时间币） |
| `POST` | `/api/v1/orders/{id}/cancel` | 发起人 / `ROLE_ADMIN` / `ROLE_GRID_WORKER`（限本网格） | — | `PENDING` 状态下取消工单，原路解冻补贴与时间币；网格员跨网格取消返回 `40302` |
| `GET` | `/api/v1/orders/pool` | `ROLE_VOLUNTEER`, `ROLE_ADMIN`, `ROLE_GRID_WORKER` | **强制脱敏**（仅展示楼栋区位，隐去电话与室号） | 分页查询社区公海待接单任务池（按紧急度与发布时间排序） |
| `POST` | `/api/v1/orders/{id}/grab` | `ROLE_VOLUNTEER` | — | **公海高并发抢单**（Redisson 分布式锁外层 + 事务内校验在途上限与数据库乐观锁） |
| `GET` | `/api/v1/orders/{id}/recommend-volunteers` | `ROLE_ADMIN`, `ROLE_GRID_WORKER`（限本网格） | — | **多属性加权智能推荐派单候选榜单**（返回 Haversine 距离及 4 维度可解释打分明细；网格员跨网格拦截 `40302`） |
| `POST` | `/api/v1/orders/{id}/dispatch` | `ROLE_ADMIN`, `ROLE_GRID_WORKER`（限本网格） | — | 调度员确认指派目标志愿者，工单流转至 `ACCEPTED` 并保存打分明细快照；网格员跨网格拦截 `40302` |
| `GET` | `/api/v1/orders/{id}` | 相关参与方 / 网格员 / 管理员 | **动态脱敏**：志愿者仅在本单 `ACCEPTED`/`IN_SERVICE` 期间可见电话与室号 | 查询工单全链路详情（含打卡日志、水印照片、评价与风控状态） |
| `GET` | `/api/v1/orders/my` | 已登录 | 按角色动态脱敏 | 分页查询“我的工单”（老人/子女看需求单、志愿者看接单履约单） |

**示例：`GET /api/v1/orders/{id}/recommend-volunteers` 响应（可解释智能推荐）**
```json
{
  "code": 200,
  "message": "查询成功",
  "data": {
    "orderId": 2001,
    "categoryName": "助医陪诊",
    "requiredSkillTag": "MEDICAL_ESCORT",
    "weights": {
      "distance": 0.35,
      "skill": 0.30,
      "rating": 0.20,
      "load": 0.15
    },
    "candidates": [
      {
        "volunteerUserId": 205,
        "realName": "林晓梅",
        "homeGridName": "阳光社区第一网格",
        "skillTags": ["MEDICAL_ESCORT", "COMPANION"],
        "distanceKm": 0.32,
        "avgRating": 4.95,
        "activeOrderCount": 0,
        "totalScore": 97.56,
        "scoreBreakdown": {
          "distanceScore": 0.936,
          "distanceWeighted": 32.76,
          "skillScore": 1.000,
          "skillWeighted": 30.00,
          "ratingScore": 0.990,
          "ratingWeighted": 19.80,
          "loadScore": 1.000,
          "loadWeighted": 15.00
        }
      }
    ]
  }
}
```

---

### 2.5 模块五：防作弊履约打卡、水印上传、评价与异常复核

| 方法 | 路径 | 权限要求 | 功能说明 |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/files/watermark-upload` | `ROLE_VOLUNTEER` | 上传完工现场照片（后端 `Graphics2D` 自动加盖时间/网格/工单号水印并返回访问 URL） |
| `POST` | `/api/v1/orders/{id}/check-in` | `ROLE_VOLUNTEER`（本单接单人） | 上门签入打卡（提交 `lat`/`lng`/`isMockLocation`，校验地理围栏并流转至 `IN_SERVICE`） |
| `POST` | `/api/v1/orders/{id}/check-out` | `ROLE_VOLUNTEER`（本单接单人） | 完工签出（提交经纬度 + 1~3 张水印照片 URL，计算 `actualMinutes`，流转至 `WAIT_EVALUATE` 并恢复老人脱敏） |
| `POST` | `/api/v1/orders/{id}/evaluate` | `ROLE_ELDER`, `ROLE_FAMILY`, `ROLE_GRID_WORKER` | 提交 1~5 星评分、评语或主动申诉；同步触发三类风控校验（正常直通 `COMPLETED` 自动结算，异常拦截至 `REVIEW_REQUIRED`） |
| `POST` | `/api/v1/orders/{id}/volunteer-feedback` | `ROLE_VOLUNTEER`（本单接单人） | 志愿者补充提交老人现场状态反馈备注 |
| `GET` | `/api/v1/admin/reviews` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | 分页查询异常待复核及历史已复核工单队列 |
| `POST` | `/api/v1/grid/reviews/{orderId}/field-note` | `ROLE_GRID_WORKER`（限本网格）, `ROLE_ADMIN` | 网格员对归属本网格的 `REVIEW_REQUIRED` 异常工单提交一线现场核实说明（`@Size(4..420)` 校验，多次提交追加留痕不覆盖，仅记录初核意见供管理员终审，不放行资金） |
| `POST` | `/api/v1/admin/reviews/{orderId}/decide` | `ROLE_ADMIN` | 居委会管理员做出复核裁定（`APPROVED_ORIGINAL` / `APPROVED_ADJUSTED` / `REJECTED`），完整保留已有网格员现场核实轨迹并追加 `[居委会终审]` 意见，驱动结算或原路退款并记违约 |

**示例：`POST /api/v1/orders/{id}/check-out` 请求**
```json
{
  "lat": 32.061245,
  "lng": 118.796812,
  "isMockLocation": true,
  "photoUrls": [
    "/uploads/watermark/2026/12/f8a12b34c567.jpg"
  ],
  "remark": "已协助老人完成社区医院取药并送回502室"
}
```

---

### 2.6 模块六：“时间银行”账务与社区爱心驿站

| 方法 | 路径 | 权限要求 | 功能说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/timebank/account` | 已登录 | 查询当前用户（或指定已绑定父母 `elderId`）的时间银行双指标账户与冻结明细 |
| `GET` | `/api/v1/timebank/ledgers` | 已登录 | 分页查询不可篡改账务流水（支持按 `bizType`、`assetType`、时间范围筛选） |
| `POST` | `/api/v1/timebank/transfer` | `ROLE_FAMILY`, `ROLE_VOLUNTEER` | **亲情代际转赠**：校验亲情绑定后，事务 + 乐观锁原子划转可流通时间币（保留转出方累计荣誉工时不变，写同 `biz_no` 双边流水） |
| `POST` | `/api/v1/admin/timebank/subsidy/grant` | `ROLE_ADMIN` | 管理员为指定困难老人手动追加发放定向公益补贴并记流水 |
| `GET` | `/api/v1/mall/items` | 已登录 | 查询社区爱心驿站上架物资列表 |
| `POST` | `/api/v1/admin/mall/items` | `ROLE_ADMIN` | 新增/编辑/上下架爱心驿站商品与库存 |
| `POST` | `/api/v1/mall/exchanges` | 已登录 | 使用可用时间币兑换物资（乐观锁原子扣库存与时间币，生成 8 位唯一核销码） |
| `GET` | `/api/v1/mall/exchanges/my` | 已登录 | 查询本人兑换记录与核销码 |
| `POST` | `/api/v1/mall/exchanges/{id}/cancel` | 兑换人本人 | 未核销（`PENDING_VERIFY`）前撤单，原子退还时间币并回补商品库存 |
| `POST` | `/api/v1/admin/mall/exchanges/verify` | `ROLE_ADMIN`, `ROLE_GRID_WORKER` | 输入 8 位核销码完成驿站物资线下核销发放（状态置为 `VERIFIED`） |

---

### 2.7 模块七：社区老龄态势感知指挥屏与网格员一线工作台（角色彻底分权）

| 方法 | 路径 | 权限要求 | 缓存策略 | 对应可视化与业务场景 |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/dashboard/overview` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：顶部 4 列可行动 KPI 带（在册/重点老人数、公海待接单、异常风控待复核、时间银行流通量与志愿工时） |
| `GET` | `/api/v1/dashboard/elder-structure` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：老龄照护分级与高龄年龄段分布（驱动交互式 SVG 环形图与档案带参下钻） |
| `GET` | `/api/v1/dashboard/order-trend` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：近 6 个月有效服务量与完单率双视角走势（剔除已取消/驳回单，保障状态与 5 类目 `series`/`categoryTotals` 口径 100% 一致） |
| `GET` | `/api/v1/dashboard/grid-heatmap` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：社区四网格与 12 楼栋离线热力空间矩阵（支持点击下钻） |
| `GET` | `/api/v1/dashboard/live-alerts` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：实时待办与风控预警自动巡航动态（严格脱敏姓氏与楼栋，支持直达处置） |
| `GET` | `/api/v1/dashboard/sla-metrics` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：平均接单响应时间、准时履约率、异常工单拦截率及 5星–1星分布（驱动 **ECharts 5** 服务口碑柱状图） |
| `GET` | `/api/v1/dashboard/volunteer-rank` | **`ROLE_ADMIN`** | Redis 60s | 居委会管理员专属：中国红志愿互助红榜（含星级、完单数、累计荣誉工时）及社区亲情代际转赠统计 |
| `GET` | `/api/v1/grid/workbench` | **`ROLE_GRID_WORKER`** | 实时聚合 | **网格员专属一线工作台**（严禁管理员访问以防绕过 `@Sensitive` 明文审计）：强制锁定当前网格员 `gridId`（Fail-Closed），通过强类型 `GridWorkbenchVO` 返回本网格 3 栋楼概况、待接工单、待核实异常单、重点巡访老人与真实 `PENDING_VERIFY` 驿站待核销数 |

> 注：`/api/v1/dashboard/**` 仅对 `ROLE_ADMIN` 开放，`/api/v1/grid/workbench` 仅对 `ROLE_GRID_WORKER` 开放，前后端路由与方法鉴权双层隔离，彻底实现“居委会统筹终审 + 网格员包片核实”双岗分权与零审计绕过。
