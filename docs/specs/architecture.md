# 系统总体架构与核心机制详细设计说明书

**项目名称**：基于 Spring Boot 3 的智慧社区居家养老互助服务系统  
**文档版本**：v1.0（系统设计基线）  
**对应论文章节**：第 4 章 系统总体与详细设计（4.1 总体架构设计、4.2 核心技术机制设计）  
**配套图表**：`docs/diagrams/05-architecture.mmd`、`07-state-order.puml`、`08-sequence-grab-order.puml`、`09-sequence-timebank.puml`

---

## 1. 系统总体分层架构

本系统采用前后端分离的 **“B/S 管理后台（PC 端 + ECharts 态势感知大屏）+ 响应式轻量 Web（移动自适应 H5 + 长辈关怀模式）”** 架构，后端基于 **Spring Boot 3 (JDK 17)** 构建单体模块化领域分层服务，兼顾毕业设计工程复杂度与生产级并发可靠性。

系统自顶向下划分为 5 个逻辑层次（详见 `docs/diagrams/05-architecture.mmd`）：

| 层次 | 核心组件与技术选型 | 职责边界 |
| :--- | :--- | :--- |
| **1. 端侧表现层** | Vue 3 + Vite + Pinia + Vue Router；PC 端 Element Plus + ECharts 5（`/admin/*`）；移动端 Vant 4 + 长辈关怀模式主题（`/m/*`） | 承担双端交互、适老化大字号高对比度切换、动态菜单路由守卫、位置坐标获取（含模拟定位演示开关）及态势大屏可视化渲染。 |
| **2. 网关与安全过滤层** | Spring Security 6 + JWT Filter + 全局异常处理器（`@RestControllerAdvice`）+ `SensitiveContextFilter` | 统一承载无状态 JWT 令牌验签、Redis 黑名单校验、RBAC 方法级鉴权（`@PreAuthorize`）、请求参数校验（Jakarta Validation）以及 `ThreadLocal` 脱敏上下文初始化与清理。 |
| **3. 业务应用与领域服务层** | `module.auth`、`module.elder`、`module.order`、`module.timebank`、`module.dashboard`、`module.system` | 承载养老需求提报与代理申报、撮合调度与履约闭环、时间银行双指标账务与爱心驿站、社区网格管理及大屏统计聚合。 |
| **4. 核心技术引擎层** | Redisson 分布式锁、多属性加权推荐引擎（Haversine）、`Graphics2D` 水印引擎、三类风控规则引擎、Jackson `@Sensitive` 动态脱敏序列化器、Spring Scheduled 定时调度 | 将高并发防超抢、离线地理算法、防作弊图片水印、动态隐私脱敏与月度补贴定时任务抽离为高内聚可测试组件。 |
| **5. 数据持久化与基础设施层** | MySQL 8.0（InnoDB + MyBatis-Plus）、Redis 7（缓存/黑名单/分布式锁）、本地磁盘存储（Spring 静态资源映射 `/uploads/**`） | 保障账务与工单 ACID 事务及乐观锁一致性，提供零外部收费 API 依赖的本地化图片存储与离线答辩环境支撑。 |

---

## 2. 前后端工程模块划分

### 2.1 后端分包结构规划（`backend/`）

后端采用按业务领域高内聚分包、基础能力横向抽离的结构（基础包名：`com.eldercare`）：

```text
backend/src/main/java/com/eldercare/
├── SmartEldercareApplication.java       # 启动类（开启 @EnableScheduling、@EnableMethodSecurity）
├── common/                              # 横向公共层
│   ├── result/                          # Result<T>、PageResult<T>、ErrorCode 枚举
│   ├── exception/                       # BusinessException、GlobalExceptionHandler
│   ├── enums/                           # OrderStatus、OrderChannel、AssetType、RiskType 等枚举
│   ├── sensitive/                       # @Sensitive 注解、SensitiveType、SensitiveContextHolder、SensitiveJsonSerializer
│   └── util/                            # GeoDistanceUtil(Haversine)、WatermarkUtil(Graphics2D)、MaskUtil
├── config/                              # 基础设施配置
│   ├── SecurityConfig.java              # Spring Security 6 过滤链与 BCryptPasswordEncoder
│   ├── MyBatisPlusConfig.java           # 分页插件 + OptimisticLockerInnerInterceptor 乐观锁插件
│   ├── RedissonConfig.java              # RedissonClient 分布式锁配置
│   ├── WebMvcConfig.java                # 静态资源映射（/uploads/** → 本地磁盘目录）与 CORS 配置
│   └── JacksonConfig.java               # LocalDateTime 统一序列化与 Long 精度处理
├── security/                            # 认证鉴权核心
│   ├── JwtTokenProvider.java            # JWT 生成、解析、jti 提取
│   ├── JwtAuthenticationFilter.java     # Token 解析、黑名单校验与 SecurityContext 装配
│   └── LoginUser.java                   # 封装 userId、username、roles、permissions、gridId
└── module/                              # 业务领域模块（每模块均含 controller/service/mapper/entity/dto/vo）
    ├── auth/                            # 登录登出、用户/角色/权限 RBAC、长辈模式偏好
    ├── system/                          # 社区网格、楼栋经纬度、服务类目、动态参数 sys_config、审计日志查询
    ├── elder/                           # 老人健康档案、无手机老人认领、亲情绑定、明文查阅强审计
    ├── order/                           # 三渠道下单、公海抢单(锁/事务分层)、智能推荐派单、打卡水印、评价与异常复核
    ├── timebank/                        # 双指标账务引擎、不可篡改流水、月度补贴定时任务、亲情转赠、爱心驿站兑换核销
    └── dashboard/                       # 居委会态势大屏 7 维聚合(DashboardService) + 网格员专属一线工作台(GridWorkbenchService / GridWorkbenchVO @Sensitive)
```

### 2.2 前端双端路由与适老化工程规划（`frontend/`）

前端采用单一 Vue 3 + Vite + TypeScript 工程，彻底零外部 CDN 字体依赖（100% 离线答辩可用），通过路由前缀、布局组件与角色守卫隔离品牌门户、PC 统筹后台、PC 网格一线台与移动适老化 H5：

```text
frontend/src/
├── api/                                 # 统一 Axios 封装（JWT 拦截、401/403/409/422 语义提示）
├── composables/                         # usePageMotion.ts（全站共享 GSAP 动效编排、动效开关持久化与长辈降级）
├── stores/                              # Pinia 状态管理（authStore、elderCareStore）
├── router/index.ts                      # 全局路由守卫（JWT 校验、strictAdmin 与 gridWorkerOnly 双岗隔离）
├── layouts/
│   ├── AdminLayout.vue                  # PC 侧边栏（双岗分权菜单）+ 顶栏（动效开关/新手引导/手册）
│   └── MobileLayout.vue                 # 移动顶部一键切换“长辈关怀模式”条 + Vant Tabbar
├── styles/
│   ├── tokens.css                       # 统一政务蓝 (#1E40AF) + 语义状态色设计 Token
│   ├── elder-care.css                   # 长辈关怀模式 CSS 变量覆盖（html[data-theme="elder-care"]，单栏超大按钮）
│   └── hallmark/tokens.css              # 态势大屏日光政务 / 夜间指挥双模式变量 Token
├── views/
│   ├── portal/                          # 品牌门户首页（2.5D 滚屏视差剧场 + 角色直达入口）
│   ├── auth/                            # 统一登录页（2.5D 景深交互 + 角色一键演示账号填充）
│   ├── admin/                           # 态势大屏(ECharts 5 + 交互 SVG)、网格员一线工作台、老人档案、工单调度、异常复核、时间银行、算法雷达配置
│   └── mobile/                          # 老人四大金刚区首页、子女代办与亲情转赠、志愿者公海抢单与打卡、时间存折与个人中心
└── components/                          # ProductTour.vue（视口防裁切分步漫游导览）、GuideDrawer.vue（交互使用手册）
```

**长辈关怀模式实现机制**：
- 切换按钮绑定 `elderCareStore.toggle()`，同步更新 `document.documentElement.dataset.theme = 'elder-care'`、写入 `localStorage` 并异步调用 `PATCH /api/v1/auth/me/care-mode` 持久化到 `sys_user.elder_care_mode`。
- 启用后 CSS 变量与适老化规则全局生效：基础正文 `20px`、标题 `26px`、主操作按钮最小高度 `56px`、四大高频服务卡片切换为**单栏超大触控按钮布局（`grid-template-columns: 1fr`）**，高对比深炭墨 `#090D14` 配纯白 `#FFFFFF`（对比度 > 16:1），同时自动停用闪烁与弹跳动效，保证高龄阅读零眩晕与 2 步完成下单。

---

## 3. 核心业务与技术机制详细设计

### 3.1 无手机老人独立建模与双轨冻结单账本机制

针对高龄/失能老人无智能手机的痛点及补贴套利风险，数据模型采用两项关键设计：

1. **身份与档案解耦 + 零迁移认领**：
   - 老人健康档案 `elder_profile` 独立建表，`user_id` 允许为 `NULL`。网格员或管理员建档时，事务内同步创建一条 `time_bank_account`（`elder_id = elder.id, user_id = NULL`）并按老龄/独居/失能等级自动发放首月公益补贴（写 `SUBSIDY_GRANT` 流水）。
   - 当无手机老人后续具备登录条件并绑定手机号认领账号时，系统创建 `sys_user`（授予 `ROLE_ELDER`），在同一事务内回填 `elder_profile.user_id` 与 `time_bank_account.user_id`，历史工单、补贴额度与时间币流水完整继承，无需任何账户合并或资金迁移。若该低龄老人同时追加 `ROLE_VOLUNTEER` 角色，其服务赚取的时间币与荣誉工时直接进入同一账户，实现真正的**双指标单账本**。
2. **双轨冻结防套利机制**：
   - `time_bank_account` 维护 5 个核心数值字段：`time_coin_balance`（可用时间币）、`frozen_coin`（冻结时间币）、`monthly_subsidy_balance`（当月剩余公益补贴）、`frozen_subsidy`（冻结公益补贴）、`total_volunteer_hours`（只增不减累计荣誉工时）。
   - **下单冻结规则**：设本次预估需冻结总额 $C_{\text{est}} = \text{base\_hours} \times \text{difficulty\_factor} \times 10$：
     - 优先冻结公益补贴：$F_{\text{sub}} = \min(\text{monthly\_subsidy\_balance}, C_{\text{est}})$；
     - 不足部分冻结时间币：$F_{\text{coin}} = C_{\text{est}} - F_{\text{sub}}$；
     - 若 $\text{time\_coin\_balance} < F_{\text{coin}}$，则抛出业务异常 `42201` 阻断下单。
     - 将 $F_{\text{sub}}$ 与 $F_{\text{coin}}$ 分别落库至工单表 `frozen_subsidy_amount` / `frozen_coin_amount`，并更新账户对应冻结字段 + 写入 `ORDER_FREEZE` 流水。
   - **取消/驳回原路解冻规则**：严格按工单快照将 `frozen_subsidy_amount` 退回 `monthly_subsidy_balance`、将 `frozen_coin_amount` 退回 `time_coin_balance`，杜绝将不可转让的公益补贴通过“下单→撤单”洗白为可转赠时间币。
   - **结算多退少补规则**：设核定应结算时间币为 $C_{\text{actual}}$（正常单按实际时长与预估时长规则核定，复核调整单按管理员核定值）：
     - 若 $C_{\text{actual}} \le C_{\text{est}}$：优先核销 `frozen_subsidy_amount`，再核销 `frozen_coin_amount`；剩余未消耗部分优先退回 `time_coin_balance`、其次退回 `monthly_subsidy_balance`（最大程度保障老人自有时间币利益）；
     - 若 $C_{\text{actual}} > C_{\text{est}}$（仅管理员复核调增时长时触发）：全部核销已冻结额度，差额部分依次从老人可用补贴、可用时间币中补扣（若仍不足则以社区公益兜底补贴补足差额并单独记流水，保证志愿者应得报酬 100% 足额到账）。
   - **并发一致性保障**：所有余额变更操作（冻结、解冻、结算、转赠、兑换）均受 `@Transactional(rollbackFor = Exception.class)` 与 MyBatis-Plus 乐观锁 `@Version` 保护；转赠等涉及双账户变更的操作按 `Math.min(accountIdA, accountIdB)` **升序加锁/更新顺序**执行，彻底避免双向并发转账死锁；若发生乐观锁冲突则最多有限重试 3 次，仍冲突则返回 `40902`。

---

### 3.2 高并发公海抢单双重防超抢架构

为满足 NFR-01（50~100 并发线程争抢同一工单严格仅 1 次成功、0 次超抢），系统设计**“Redisson 分布式锁外层 + Spring 事务与数据库乐观锁内层”**双保险架构（详见 `docs/diagrams/08-sequence-grab-order.puml`）：

1. **锁粒度与 Key 设计**：`lock:order:grab:{orderId}`，不同工单之间零锁竞争，吞吐量水平扩展。
2. **关键防坑设计——事务提交必须在释放锁之前**：
   - 严禁在同一个 `@Transactional` 方法内直接 `lock.tryLock()` 与 `lock.unlock()`（否则 `finally` 中释放锁时 Spring 事务尚未 `COMMIT`，下一个线程拿到锁后会读到旧状态导致并发失败或超抢）。
   - 采用两层 Service 拆分：
     - 外层 `OrderGrabService.grabOrder(orderId, volunteerId)`（**无 `@Transactional`**）：调用 `RLock.tryLock(0, 10, TimeUnit.SECONDS)`（或使用默认看门狗租期快速失败策略，高并发抢单推荐 `waitTime = 0` 或极短 `waitTime = 200ms`，未抢到锁立即返回 `40901` 提升并发响应速度）；
     - 内层 `OrderGrabTxService.doGrabInTransaction(orderId, volunteerId)`（**`@Transactional(rollbackFor = Exception.class)`**）：
       1. 查询工单，校验 `status == PENDING`；
       2. 查询该志愿者当前处于 `ACCEPTED` 或 `IN_SERVICE` 的在途工单数，若 $\ge \text{maxActiveOrders}$（默认 3，读自 `sys_config`），抛出 `42202`；
       3. 执行数据库条件乐观锁更新：
          ```sql
          UPDATE service_order
          SET status = 'ACCEPTED',
              volunteer_user_id = #{volunteerId},
              dispatch_mode = 'POOL_GRAB',
              accepted_at = NOW(),
              version = version + 1
          WHERE id = #{orderId}
            AND status = 'PENDING'
            AND version = #{expectedVersion};
          ```
       4. 若影响行数 `rows == 0`，抛出并发抢单冲突异常 `40901`；
       5. 同步更新 `volunteer_profile.active_order_count = active_order_count + 1`；
     - 内层方法返回并完成数据库 `COMMIT` 后，外层 `finally` 块校验 `lock.isHeldByCurrentThread()` 并调用 `lock.unlock()`。

---

### 3.3 多属性加权智能推荐派单算法（可解释离线推荐）

针对高龄、失能、紧急或专业技能型工单，调度员可触发智能推荐派单，系统完全基于内置社区网格/楼栋经纬度离线计算，无需任何收费地图 API。

#### 1. 候选志愿者预筛选
从 `volunteer_profile` 关联 `sys_user` 筛选同时满足以下条件的候选集合 $\mathcal{V}$：
- 账号状态正常（`sys_user.status = 1`）且志愿者处于可接单状态（`available_status = 1`）；
- 当前在途工单数严格小于上限（`active_order_count < maxActiveOrders`）；
- 若工单所属老人绑定了该志愿者为自身账号（同一人），排除自接自单。

#### 2. Haversine 球面距离计算
设目标服务楼栋经纬度为 $(\phi_1, \lambda_1)$，志愿者常驻网格中心经纬度为 $(\phi_2, \lambda_2)$（均转为弧度），地球平均半径 $R = 6371.0\text{ km}$：

$$a = \sin^2\left(\frac{\phi_2 - \phi_1}{2}\right) + \cos(\phi_1)\cos(\phi_2)\sin^2\left(\frac{\lambda_2 - \lambda_1}{2}\right)$$
$$d_i = 2R \cdot \text{atan2}\left(\sqrt{a}, \sqrt{1 - a}\right)$$

#### 3. 四维度归一化打分模型
对于候选志愿者 $v_i \in \mathcal{V}$，分别计算 4 个归一化指标（取值均位于 $[0, 1]$）：

| 维度 | 符号 | 默认权重 | 计算公式与规则 |
| :--- | :---: | :---: | :--- |
| **地理距离得分** | $D_i$ | $w_1 = 0.35$ | $D_i = \max\left(0,\; 1 - \dfrac{d_i}{d_{\max}}\right)$，其中社区最大有效覆盖半径 $d_{\max}$ 默认取 `5.0 km`（可配置）。 |
| **专业技能匹配度** | $K_i$ | $w_2 = 0.30$ | 若服务类目要求特定技能标签 `required_skill_tag`：① 志愿者技能集包含该标签则 $K_i = 1.0$；② 服务无特定要求（通用助老）则 $K_i = 1.0$；③ 不含专属标签但具备相关通用照护标签则 $K_i = 0.5$；④ 完全不匹配则 $K_i = 0.2$。 |
| **历史综合评分** | $R_i$ | $w_3 = 0.20$ | $R_i = \dfrac{\text{avg\_rating}_i}{5.0}$（新注册志愿者初始冷启动评分 `5.00`，若存在违约记录则每违约 1 次附加衰减因子 `-0.05`，下限 `0.0`）。 |
| **当前空闲度/负载** | $L_i$ | $w_4 = 0.15$ | $L_i = \max\left(0,\; 1 - \dfrac{\text{active\_order\_count}_i}{\text{maxActiveOrders}}\right)$，在途工单越少得分越高。 |

综合推荐分按线性加权求和并按总分降序返回 Top $K$（默认 Top 10）：

$$S_i = w_1 D_i + w_2 K_i + w_3 R_i + w_4 L_i, \qquad \sum_{k=1}^{4} w_k = 1,\; w_k \ge 0$$

- **后台动态调参**：管理员修改 `sys_config` 中的 `dispatch.weight.*` 参数时，后端强校验 $|(w_1+w_2+w_3+w_4) - 1.0| < 10^{-4}$ 且每项 $\ge 0$，保存后立即失效 Redis 缓存 `sys:config:DISPATCH_WEIGHT` 实现实时生效。
- **可解释性输出与快照留痕**：推荐接口返回每位候选志愿者的 `totalScore`（百分制或 0~100 展示值）、`distanceKm`、以及 `scoreBreakdown`（4 个维度的原始值、归一化分与加权贡献值），前端以雷达图/堆叠柱状图直观展示；确认派单后将选中志愿者的打分快照持久化至 `service_order.dispatch_score_snapshot`，便于论文展示与事后追溯。

---

### 3.4 线下履约防作弊与三类风控自动拦截

1. **地理围栏签入/签出校验**：
   - 志愿者签入（Check-in）与签出（Check-out）均提交经纬度 `(lat, lng)` 及 `isMockLocation` 标识（支持 H5 调试/答辩演示模式下选择预设楼栋坐标或模拟偏移坐标测试围栏拦截）。
   - 后端使用 Haversine 公式计算打卡点与工单快照楼栋坐标 `(service_lat, service_lng)` 的距离 `distanceMeters`，与系统配置 `risk.geofence_radius_meters`（默认 `200` 米）比对：$\le 200\text{m}$ 标记 `geofence_passed = 1`，否则标记 `geofence_passed = 0`。
2. **Java `Graphics2D` 抗篡改现场水印管线**：
   - 志愿者签出前调用 `/api/v1/files/watermark-upload` 上传 1~3 张现场图片（校验 MIME 类型为 `image/jpeg`、`image/png`、`image/webp`，单张 $\le 5\text{MB}$）。
   - 后端 `WatermarkUtil` 执行：① 使用 `ImageIO.read` 解码，按长边最大 1600px 等比缩放；② 创建 `BufferedImage` 开启抗锯齿（`RenderingHints.KEY_TEXT_ANTIALIASING`）；③ 在右下角绘制半透明深色圆角矩形底衬（`rgba(15, 23, 42, 0.65)`），以白色清晰中文字体绘制三行不可擦除水印：`时间：2026-12-14 14:32:18`、`网格：阳光社区第一网格·3栋`、`工单：ORD202612140001`；④ 写入本地目录 `${app.upload.base-dir}/watermark/yyyy/MM/{uuid}.jpg` 并返回 `/uploads/watermark/yyyy/MM/{uuid}.jpg`。
3. **三类异常自动拦截规则引擎**：
   - 当工单在 `WAIT_EVALUATE` 状态收到评价/申诉，或超时 48 小时由定时任务触发默认好评时，风控引擎按以下规则逐项检测并收集 `risk_reasons` 列表：
     - **风控 A（低分或主动申诉）**：`elder_rating <= 2` 或 `is_complaint == 1` → 记入 `LOW_RATING` / `COMPLAINT`；
     - **风控 B（服务时长异常）**：`actual_minutes < minDurationMinutes`（默认 `< 5` 分钟，疑似刷单）记入 `DURATION_SHORT`；或 `actual_minutes > estimated_hours * 60 * maxDurationMultiplier`（默认 `> 3.0` 倍预估时长，疑似忘签退）记入 `DURATION_LONG`；
     - **风控 C（地理围栏偏离）**：该工单的 `CHECK_IN` 或 `CHECK_OUT` 履约日志中存在 `geofence_passed == 0` → 记入 `GEOFENCE_EXCEED`。
   - **分流处理**：
     - 若 `risk_reasons` 为空：工单直接转 `COMPLETED` 并在同一事务内执行时间银行自动结算；
     - 若 `risk_reasons` 非空：工单转 `REVIEW_REQUIRED`，创建 `order_anomaly_review` 待审记录，**暂停时间币结算**，等待居委会管理员人工核查水印照片与围栏距离后裁定（原样通过 / 调整时长通过 / 驳回判无效并记违约）。

---

### 3.5 `@Sensitive` 上下文动态脱敏与明文查阅审计

为彻底落实老龄隐私安全红线，避免在 Controller/Service 中散落硬编码掩码逻辑，系统设计**注解驱动 + 线程上下文感知的 Jackson 动态序列化器**：

#### 1. 核心组件协作流程
1. **自定义注解 `@Sensitive`**：标注在所有返回老龄敏感信息的 VO 字段上：
   ```java
   @Target(ElementType.FIELD)
   @Retention(RetentionPolicy.RUNTIME)
   @JacksonAnnotationsInside
   @JsonSerialize(using = SensitiveJsonSerializer.class)
   public @interface Sensitive {
       SensitiveType value(); // ID_CARD, PHONE, ROOM_NO, HEALTH_NOTE
   }
   ```
2. **线程上下文 `SensitiveContextHolder`**：
   - `SensitiveContext` 存放：`userId`、`Set<String> roles`、`Long userGridId`、`boolean forceUnmask`（仅管理员调用专门明文接口时显式置 `true`）、`Set<Long> allowedElderIds`（由工单详情/档案详情服务根据当前用户业务上下文动态注入）。
   - `SensitiveContextFilter` 在请求进入时根据 `SecurityContext` 初始化基础上下文，在 `finally` 中强制调用 `SensitiveContextHolder.clear()` 防止线程池脏数据复用。
3. **分级动态放行矩阵**（VO 实现 `ElderDataScoped` 接口暴露 `getElderId()` 与 `getGridId()`，或在 Service 层按当前单条记录校验后写入 `allowedElderIds`）：

| 当前角色 | 访问场景 | 身份证号 (`ID_CARD`) | 手机号 (`PHONE`) | 详细门牌 (`ROOM_NO`) | 慢病/失能备注 (`HEALTH_NOTE`) |
| :--- | :--- | :---: | :---: | :---: | :---: |
| **居委会管理员** | 列表/常规详情页 | 脱敏 (`320***********1234`) | 脱敏 (`138****5678`) | 脱敏 (`3栋****`) | 脱敏 (`[已脱敏健康备注]`) |
| **居委会管理员** | 调用 `POST /elders/{id}/unmask`（填事由） | **明文 + 强审计** | **明文 + 强审计** | **明文 + 强审计** | **明文 + 强审计** |
| **社区网格员** | 查看**本网格**老人档案/工单 | 脱敏（身份证始终保护） | **明文** | **明文** | **明文** |
| **社区网格员** | 查看**跨网格**老人档案/工单 | 脱敏 | 脱敏 | 脱敏 | 脱敏 |
| **志愿者** | 公海大厅 / 已完结 / 已取消工单 | 脱敏 | 脱敏 | 脱敏 | 脱敏 |
| **志愿者** | **本人已接单且处于 `ACCEPTED` / `IN_SERVICE`** 的工单详情 | 脱敏 | **明文** | **明文** | 脱敏（仅展示必要照护提示） |
| **老人本人 / 已绑定子女** | 查看本人或已绑定父母的档案/工单 | 脱敏（后4位可见） | **明文** | **明文** | **明文** |

4. **明文查阅强制审计闭环**：管理员调用 `POST /api/v1/elders/{id}/unmask` 时，必须提交非空查阅事由 `reason`（至少 4 个字符）；后端先写入 `sensitive_audit_log`（含 `operator_user_id`、`target_elder_id`、`target_fields`、`reason`、`client_ip`、`request_uri`、`created_at`），审计落库成功后再置 `SensitiveContext.forceUnmask = true` 返回明文 VO，确保**无审计则无明文**。

---

### 3.6 Redis Key 规范与定时任务设计

| Redis Key 模式 | 数据类型 | TTL / 释放策略 | 用途说明 |
| :--- | :--- | :--- | :--- |
| `auth:blacklist:{jti}` | String | 与 JWT 剩余有效期一致 | 用户退出登录或禁用账号后的 JWT 黑名单 |
| `lock:order:grab:{orderId}` | Redisson RLock | 自动看门狗 / `finally` 释放 | 公海抢单分布式互斥锁 |
| `sys:config:key:{configKey}` | String | 30 分钟（后台修改主动删除） | 推荐权重、风控阈值、补贴规则配置缓存 |
| `eldercare:ratelimit:{biz}:{subject}` | String (Counter) | 按 `@RateLimit.windowSeconds` 自动过期 | 登录 IP 限流与下单/转赠/兑换用户级防重提交 |
| `dashboard:stats:{panel}:{gridId}` | String (JSON) | 60 秒（支持大屏手动刷新参数） | ECharts 态势感知大屏聚合查询短时缓存 |

**核心定时任务（Spring `@Scheduled`）**：
1. **月度社区公益补贴自动发放**（`0 5 0 1 * ?`，每月 1 日 00:05）：扫描全部有效老人健康档案，按 `sys_config` 中配置的补贴分级规则重置并补发当月 `monthly_subsidy_balance`，逐户记录 `SUBSIDY_RESET` / `SUBSIDY_GRANT` 流水（幂等键按 `SUBSIDY-{yyyyMM}-{elderId}` 防止重复发放）。
2. **工单超时自动好评与结算**（`0 */30 * * * ?`，每 30 分钟执行一次）：扫描处于 `WAIT_EVALUATE` 且 `checkout_at` 超过 48 小时的工单，自动写入 5 星默认评价（`is_auto_rated = 1`）并触发风控校验与自动结算/异常分流。
