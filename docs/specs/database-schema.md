# 数据库物理设计与建表规范说明书

**项目名称**：基于 Spring Boot 3 的智慧社区居家养老互助服务系统  
**文档版本**：v1.0（数据库设计基线）  
**数据库引擎**：MySQL 8.0（InnoDB、`utf8mb4`、`utf8mb4_0900_ai_ci`）  
**对应论文章节**：第 4 章 系统总体与详细设计（4.3 数据库设计）  
**配套图表**：`docs/diagrams/06-er-diagram.mmd`

---

## 1. 数据库设计全局约定

1. **命名规范**：全部表名、字段名使用小写蛇形命名（`snake_case`），按业务域划分前缀（`sys_`、`community_`、`elder_`、`family_`、`volunteer_`、`service_`、`order_`、`time_bank_`、`mall_`、`sensitive_`）。
2. **主键与外键策略**：
   - 所有业务表统一采用 `BIGINT UNSIGNED AUTO_INCREMENT` 代理主键 `id`；
   - 遵循高并发工程最佳实践，表间关联采用**逻辑外键 + 索引约束**（在应用层事务与业务校验中保障参照完整性），避免物理外键锁表引发高并发死锁；概念关系详见 `docs/diagrams/06-er-diagram.mmd`。
3. **精度与时间规范**：
   - 时间币、公益补贴、志愿工时统一使用 `DECIMAL(10,2)` 精确十进制类型，严禁使用 `FLOAT`/`DOUBLE`；
   - 经纬度坐标统一使用 `DECIMAL(10,6)`（精度可达 ~0.11 米，完全满足社区楼栋级 Haversine 距离与地理围栏计算）；
   - 时间字段统一使用 `DATETIME`（默认 `CURRENT_TIMESTAMP`）。
4. **并发与审计红线**：
   - `service_order`、`time_bank_account`、`mall_item` 强制包含 `version INT NOT NULL DEFAULT 0` 乐观锁字段；
   - `time_bank_ledger` 与 `sensitive_audit_log` 为**只增不改（Append-Only）不可篡改表**，应用层严禁提供 `UPDATE` / `DELETE` 接口。

---

## 2. 数据表总览（5 大业务域 · 共 21 张表）

| 序号 | 所属业务域 | 表名 | 中文名称 | 核心作用 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | 权限与网格域 | `sys_user` | 系统用户账号表 | 统一登录账号、多角色载体、长辈关怀模式偏好持久化 |
| 2 | 权限与网格域 | `sys_role` | 系统角色表 | 5 类核心角色定义（管理员/网格员/志愿者/子女/老人） |
| 3 | 权限与网格域 | `sys_permission` | 菜单与按钮权限表 | PC 端动态菜单与后端接口权限码 |
| 4 | 权限与网格域 | `sys_user_role` | 用户-角色关联表 | 支撑“子女 + 志愿者”等多角色复合身份 |
| 5 | 权限与网格域 | `sys_role_permission` | 角色-权限关联表 | RBAC 角色授权映射 |
| 6 | 权限与网格域 | `community_grid` | 社区网格表 | 社区网格划分与中心经纬度坐标 |
| 7 | 权限与网格域 | `community_building` | 社区楼栋表 | 精确楼栋经纬度（离线 Haversine 与地理围栏基准） |
| 8 | 老人与志愿者域 | `elder_profile` | 老人健康档案表 | 独立于账号的老人主数据（支持无手机老人建档与后续认领） |
| 9 | 老人与志愿者域 | `family_elder_bind` | 亲情关系绑定表 | 子女/家属与父母档案绑定关系（代客下单与代际转赠前置凭证） |
| 10 | 老人与志愿者域 | `volunteer_profile` | 志愿者专业画像表 | 技能标签、常驻坐标、评分、在途负载与违约次数 |
| 11 | 工单与履约域 | `service_category` | 助老服务类目表 | 助餐/助医/助洁/代购等类目、基准时长与难度系数 |
| 12 | 工单与履约域 | `service_order` | 助老服务工单表 | 工单全生命周期、双项冻结快照、派单打分快照与乐观锁 |
| 13 | 工单与履约域 | `order_fulfillment_log` | 工单履约打卡日志表 | 签入/签出经纬度、围栏距离、模拟定位标记与水印照片 URL |
| 14 | 工单与履约域 | `order_evaluation` | 双向服务评价与申诉表 | 老人/子女星级评分与申诉、志愿者反馈、超时自动好评标记 |
| 15 | 工单与履约域 | `order_anomaly_review` | 异常工单人工复核表 | 三类风控触发记录与居委会管理员复核裁定结果 |
| 16 | 时间银行与驿站域 | `time_bank_account` | 时间银行独立账户表 | 双指标单账本、双轨冻结（补贴/时间币分离）、乐观锁 |
| 17 | 时间银行与驿站域 | `time_bank_ledger` | 时间银行不可篡改流水表 | 全链路收支/冻结/转赠/补贴/兑换明细流水（含 `biz_no`） |
| 18 | 时间银行与驿站域 | `mall_item` | 爱心驿站物资商品表 | 兑换物资目录、所需时间币、库存与乐观锁防超卖 |
| 19 | 时间银行与驿站域 | `mall_exchange_order` | 物资兑换与核销订单表 | 8 位唯一核销码、核销状态、核销人与核销时间 |
| 20 | 配置与审计域 | `sys_config` | 系统动态参数配置表 | 推荐派单权重、地理围栏/时长风控阈值、公益补贴分级标准 |
| 21 | 配置与审计域 | `sensitive_audit_log` | 敏感数据明文查阅审计表 | 管理员申请查看敏感字段明文的强制留痕审计日志 |

---

## 3. 分域物理表结构与完整 MySQL 8.0 DDL

### 3.1 域一：权限认证与社区网格基础设施（7 张表）

```sql
-- =========================================================================
-- 1. 系统用户账号表 (sys_user)
-- =========================================================================
CREATE TABLE sys_user (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户主键ID',
    username        VARCHAR(64)     NOT NULL COMMENT '登录账号(唯一)',
    password_hash   VARCHAR(100)    NOT NULL COMMENT 'BCrypt加密密码哈希',
    real_name       VARCHAR(64)     NOT NULL COMMENT '真实姓名',
    phone           VARCHAR(20)     NOT NULL COMMENT '手机号(唯一)',
    avatar_url      VARCHAR(255)    DEFAULT NULL COMMENT '头像访问路径',
    gender          TINYINT         NOT NULL DEFAULT 0 COMMENT '性别: 0未知 1男 2女',
    grid_id         BIGINT UNSIGNED DEFAULT NULL COMMENT '所属/负责社区网格ID(网格员数据隔离与志愿者常驻参考)',
    elder_care_mode TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '长辈关怀模式偏好: 0标准模式 1长辈关怀模式',
    status          TINYINT         NOT NULL DEFAULT 1 COMMENT '账号状态: 1正常 0禁用',
    deleted         TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删除 1已删除',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    UNIQUE KEY uk_sys_user_phone (phone),
    KEY idx_sys_user_grid_id (grid_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统统一用户账号表';

-- =========================================================================
-- 2. 系统角色表 (sys_role)
-- =========================================================================
CREATE TABLE sys_role (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色主键ID',
    role_code   VARCHAR(32)     NOT NULL COMMENT '角色编码: ROLE_ADMIN/ROLE_GRID_WORKER/ROLE_VOLUNTEER/ROLE_FAMILY/ROLE_ELDER',
    role_name   VARCHAR(64)     NOT NULL COMMENT '角色中文名称',
    description VARCHAR(255)    DEFAULT NULL COMMENT '角色职责说明',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RBAC系统角色表';

-- =========================================================================
-- 3. 菜单与按钮权限表 (sys_permission)
-- =========================================================================
CREATE TABLE sys_permission (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '权限主键ID',
    parent_id  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父级权限ID(0为顶级)',
    perm_code  VARCHAR(64)     NOT NULL COMMENT '权限标识码(如 elder:unmask, order:dispatch)',
    perm_name  VARCHAR(64)     NOT NULL COMMENT '权限/菜单名称',
    perm_type  VARCHAR(16)     NOT NULL COMMENT '类型: MENU菜单 BUTTON按钮 API接口',
    route_path VARCHAR(128)    DEFAULT NULL COMMENT '前端路由路径(仅MENU类型有效)',
    icon       VARCHAR(64)     DEFAULT NULL COMMENT '前端图标名称',
    sort_order INT             NOT NULL DEFAULT 0 COMMENT '展示排序号',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (perm_code),
    KEY idx_sys_permission_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RBAC菜单与按钮权限表';

-- =========================================================================
-- 4. 用户-角色多对多关联表 (sys_user_role)
-- =========================================================================
CREATE TABLE sys_user_role (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联主键ID',
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    role_id    BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '授权时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_user_role_role_id (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户与角色关联表(支持复合角色)';

-- =========================================================================
-- 5. 角色-权限多对多关联表 (sys_role_permission)
-- =========================================================================
CREATE TABLE sys_role_permission (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联主键ID',
    role_id       BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    permission_id BIGINT UNSIGNED NOT NULL COMMENT '权限ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_id, permission_id),
    KEY idx_role_perm_pid (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色与权限关联表';

-- =========================================================================
-- 6. 社区网格表 (community_grid)
-- =========================================================================
CREATE TABLE community_grid (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '网格主键ID',
    grid_code   VARCHAR(32)     NOT NULL COMMENT '网格编码(如 GRID-01)',
    grid_name   VARCHAR(64)     NOT NULL COMMENT '网格名称(如 阳光社区第一网格)',
    center_lat  DECIMAL(10,6)   NOT NULL COMMENT '网格中心纬度(WGS84)',
    center_lng  DECIMAL(10,6)   NOT NULL COMMENT '网格中心经度(WGS84)',
    description VARCHAR(255)    DEFAULT NULL COMMENT '网格覆盖范围描述',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_grid_code (grid_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区网格划分与中心坐标表';

-- =========================================================================
-- 7. 社区楼栋表 (community_building)
-- =========================================================================
CREATE TABLE community_building (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '楼栋主键ID',
    grid_id        BIGINT UNSIGNED NOT NULL COMMENT '所属社区网格ID',
    building_name  VARCHAR(64)     NOT NULL COMMENT '楼栋名称(如 3号楼)',
    address_detail VARCHAR(128)    NOT NULL COMMENT '楼栋标准地址(不含室号)',
    lat            DECIMAL(10,6)   NOT NULL COMMENT '楼栋精确纬度(供Haversine与围栏校验)',
    lng            DECIMAL(10,6)   NOT NULL COMMENT '楼栋精确经度(供Haversine与围栏校验)',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_building_grid_id (grid_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区楼栋精确坐标表';
```

---

### 3.2 域二：老人健康档案、亲情绑定与志愿者画像（3 张表）

```sql
-- =========================================================================
-- 8. 老人健康档案主表 (elder_profile)
-- 设计要点：user_id 可为空，允许无智能手机老人以纯档案形态接入；
-- 敏感字段 id_card / phone / room_no / chronic_diseases 输出层统一受 @Sensitive 保护
-- =========================================================================
CREATE TABLE elder_profile (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '老人档案主键ID',
    user_id                 BIGINT UNSIGNED DEFAULT NULL COMMENT '关联登录账号ID(无手机老人为空，后续可认领回填)',
    name                    VARCHAR(64)     NOT NULL COMMENT '老人姓名',
    gender                  TINYINT         NOT NULL DEFAULT 1 COMMENT '性别: 1男 2女',
    birth_date              DATE            NOT NULL COMMENT '出生日期',
    age                     INT             NOT NULL COMMENT '年龄(便于大屏年龄段聚合查询)',
    id_card                 VARCHAR(32)     NOT NULL COMMENT '身份证号(敏感字段)',
    phone                   VARCHAR(20)     DEFAULT NULL COMMENT '老人或座机联系电话(敏感字段，可空)',
    grid_id                 BIGINT UNSIGNED NOT NULL COMMENT '所属社区网格ID',
    building_id             BIGINT UNSIGNED NOT NULL COMMENT '所属楼栋ID',
    room_no                 VARCHAR(64)     NOT NULL COMMENT '详细门牌室号(敏感字段，如 2单元502室)',
    is_solitary             TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否独居老人: 0否 1是',
    disability_level        TINYINT         NOT NULL DEFAULT 0 COMMENT '失能等级: 0自理 1半失能 2全失能',
    chronic_diseases        VARCHAR(500)    DEFAULT NULL COMMENT '慢病史/过敏史/照护注意事项(敏感字段)',
    emergency_contact_name  VARCHAR(64)     DEFAULT NULL COMMENT '紧急联系人姓名',
    emergency_contact_phone VARCHAR(20)     DEFAULT NULL COMMENT '紧急联系人电话',
    created_by              BIGINT UNSIGNED NOT NULL COMMENT '建档操作人ID(网格员/管理员)',
    deleted                 TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删除 1已删除',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建档时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_elder_id_card (id_card),
    UNIQUE KEY uk_elder_user_id (user_id),
    KEY idx_elder_grid_building (grid_id, building_id),
    KEY idx_elder_care_tags (is_solitary, disability_level, age)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='独立老人健康档案表(支持无账号老人)';

-- =========================================================================
-- 9. 亲情关系绑定表 (family_elder_bind)
-- =========================================================================
CREATE TABLE family_elder_bind (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '绑定主键ID',
    family_user_id BIGINT UNSIGNED NOT NULL COMMENT '子女/家属用户ID',
    elder_id       BIGINT UNSIGNED NOT NULL COMMENT '绑定的老人档案ID',
    relation_type  VARCHAR(32)     NOT NULL COMMENT '亲属关系(如 子女/配偶/孙辈/其他亲属)',
    bind_status    VARCHAR(16)     NOT NULL DEFAULT 'APPROVED' COMMENT '绑定状态: PENDING待审核 APPROVED已生效 REJECTED已驳回',
    verify_method  VARCHAR(32)     NOT NULL COMMENT '核验方式: ID_CARD_LAST4身份证后四位 / GRID_APPROVAL网格员审核',
    verified_by    BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人ID(网格员审核时填充)',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_family_elder (family_user_id, elder_id),
    KEY idx_bind_elder_id (elder_id),
    KEY idx_bind_status (bind_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='子女家属与老人档案亲情绑定表';

-- =========================================================================
-- 10. 志愿者专业画像表 (volunteer_profile)
-- =========================================================================
CREATE TABLE volunteer_profile (
    id                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '志愿者画像主键ID',
    user_id               BIGINT UNSIGNED NOT NULL COMMENT '关联sys_user.id(唯一)',
    skill_tags            JSON            NOT NULL COMMENT '专业技能标签JSON数组(如 ["MEDICAL_ESCORT","HOUSEKEEPING","REPAIR"])',
    home_grid_id          BIGINT UNSIGNED NOT NULL COMMENT '常驻社区网格ID',
    home_lat              DECIMAL(10,6)   NOT NULL COMMENT '常驻位置纬度(默认取常驻网格中心坐标)',
    home_lng              DECIMAL(10,6)   NOT NULL COMMENT '常驻位置经度(默认取常驻网格中心坐标)',
    avg_rating            DECIMAL(3,2)    NOT NULL DEFAULT 5.00 COMMENT '历史服务综合平均评分(1.00~5.00)',
    completed_order_count INT             NOT NULL DEFAULT 0 COMMENT '累计完单总数',
    active_order_count    INT             NOT NULL DEFAULT 0 COMMENT '当前在途工单数(ACCEPTED+IN_SERVICE)',
    violation_count       INT             NOT NULL DEFAULT 0 COMMENT '异常刷单/违约扣分次数',
    star_level            TINYINT         NOT NULL DEFAULT 1 COMMENT '荣誉星级(1~5星，按累计工时自动晋级)',
    available_status      TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '接单状态: 1可接单 0暂停接单',
    created_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_volunteer_user_id (user_id),
    KEY idx_volunteer_dispatch (available_status, active_order_count, home_grid_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='志愿者专业技能与调度画像表';
```

---

### 3.3 域三：助老服务类目、工单履约与异常复核（5 张表）

```sql
-- =========================================================================
-- 11. 助老服务类目配置表 (service_category)
-- =========================================================================
CREATE TABLE service_category (
    id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '服务类目主键ID',
    category_code      VARCHAR(32)     NOT NULL COMMENT '类目编码(MEAL/MEDICAL/CLEANING/SHOPPING/REPAIR/COMPANION)',
    category_name      VARCHAR(64)     NOT NULL COMMENT '类目名称(助餐/助医/助洁/代购/维修/陪护)',
    required_skill_tag VARCHAR(32)     DEFAULT NULL COMMENT '推荐匹配的专业技能标签(NULL表示通用助老服务)',
    base_hours         DECIMAL(4,2)    NOT NULL DEFAULT 1.00 COMMENT '默认预估基础时长(小时)',
    difficulty_factor  DECIMAL(3,2)    NOT NULL DEFAULT 1.00 COMMENT '服务难度折算系数(如 1.0/1.2/1.5)',
    is_home_shortcut   TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否展示于长辈模式首页四大金刚区: 1是 0否',
    icon               VARCHAR(64)     DEFAULT NULL COMMENT '类目图标标识',
    sort_order         INT             NOT NULL DEFAULT 0 COMMENT '展示顺序',
    status             TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '启用状态: 1启用 0停用',
    created_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='助老服务类目与计价难度系数表';

-- =========================================================================
-- 12. 助老服务工单核心表 (service_order)
-- 状态机枚举(8状态)：
-- PENDING -> ACCEPTED -> IN_SERVICE -> WAIT_EVALUATE -> COMPLETED
--                    |-> CANCELLED             |-> REVIEW_REQUIRED -> COMPLETED / REJECTED
-- =========================================================================
CREATE TABLE service_order (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '工单主键ID',
    order_no                VARCHAR(32)     NOT NULL COMMENT '业务工单编号(如 ORD202612140001)',
    elder_id                BIGINT UNSIGNED NOT NULL COMMENT '受益老人档案ID',
    category_id             BIGINT UNSIGNED NOT NULL COMMENT '服务类目ID',
    order_channel           VARCHAR(16)     NOT NULL COMMENT '下单渠道: ELDER_SELF老人自主 / FAMILY_PROXY子女代办 / GRID_PROXY网格员代办',
    creator_user_id         BIGINT UNSIGNED NOT NULL COMMENT '实际发起/代办人用户ID',
    volunteer_user_id       BIGINT UNSIGNED DEFAULT NULL COMMENT '接单/指派志愿者用户ID',
    dispatch_mode           VARCHAR(16)     DEFAULT NULL COMMENT '撮合方式: POOL_GRAB公海抢单 / SMART_DISPATCH智能推荐派单',
    urgency_level           VARCHAR(16)     NOT NULL DEFAULT 'NORMAL' COMMENT '紧急程度: NORMAL常规 / URGENT紧急',
    service_grid_id         BIGINT UNSIGNED NOT NULL COMMENT '服务地点网格ID(下单快照)',
    service_building_id     BIGINT UNSIGNED NOT NULL COMMENT '服务地点楼栋ID(下单快照)',
    service_room_no         VARCHAR(64)     NOT NULL COMMENT '服务详细门牌号(敏感字段，下单快照)',
    service_lat             DECIMAL(10,6)   NOT NULL COMMENT '服务楼栋纬度快照',
    service_lng             DECIMAL(10,6)   NOT NULL COMMENT '服务楼栋经度快照',
    appointment_time        DATETIME        NOT NULL COMMENT '预约上门时间',
    remark                  VARCHAR(500)    DEFAULT NULL COMMENT '需求备注说明',
    estimated_hours         DECIMAL(4,2)    NOT NULL COMMENT '预估服务时长(小时)',
    difficulty_factor       DECIMAL(3,2)    NOT NULL COMMENT '服务难度系数快照',
    estimated_coins         DECIMAL(10,2)   NOT NULL COMMENT '预估总时间币(estimated_hours * difficulty_factor * 10)',
    frozen_subsidy_amount   DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '本单预冻结公益补贴额度(退单原路退回)',
    frozen_coin_amount      DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '本单预冻结个人时间币(退单原路退回)',
    actual_minutes          INT             DEFAULT NULL COMMENT '实际服务时长(分钟，checkout - checkin)',
    settled_coins           DECIMAL(10,2)   DEFAULT NULL COMMENT '最终核定结算时间币',
    status                  VARCHAR(24)     NOT NULL DEFAULT 'PENDING' COMMENT '工单状态(8枚举)',
    risk_flag               TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否触发异常风控拦截: 0正常 1异常',
    risk_reasons            JSON            DEFAULT NULL COMMENT '触发的风控原因数组(如 ["LOW_RATING","GEOFENCE_EXCEED"])',
    dispatch_score_snapshot JSON            DEFAULT NULL COMMENT '智能推荐派单4维度可解释打分明细快照',
    version                 INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号(高并发抢单与状态流转保护)',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    accepted_at             DATETIME        DEFAULT NULL COMMENT '接单/派单生效时间',
    checkin_at              DATETIME        DEFAULT NULL COMMENT '上门签入时间',
    checkout_at             DATETIME        DEFAULT NULL COMMENT '完工签出时间',
    completed_at            DATETIME        DEFAULT NULL COMMENT '最终归档/结算时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_order_no (order_no),
    KEY idx_order_pool (status, urgency_level, created_at),
    KEY idx_order_elder (elder_id, created_at),
    KEY idx_order_volunteer_status (volunteer_user_id, status),
    KEY idx_order_grid_created (service_grid_id, created_at),
    KEY idx_order_auto_eval (status, checkout_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='助老服务工单核心表';

-- =========================================================================
-- 13. 工单履约打卡与水印凭证表 (order_fulfillment_log)
-- =========================================================================
CREATE TABLE order_fulfillment_log (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '打卡日志主键ID',
    order_id          BIGINT UNSIGNED NOT NULL COMMENT '所属工单ID',
    volunteer_user_id BIGINT UNSIGNED NOT NULL COMMENT '打卡志愿者用户ID',
    action_type       VARCHAR(16)     NOT NULL COMMENT '打卡动作: CHECK_IN上门签入 / CHECK_OUT完工签出',
    lat               DECIMAL(10,6)   NOT NULL COMMENT '打卡采集纬度',
    lng               DECIMAL(10,6)   NOT NULL COMMENT '打卡采集经度',
    distance_meters   DECIMAL(10,2)   NOT NULL COMMENT '与目标楼栋的Haversine球面距离(米)',
    geofence_passed   TINYINT(1)      NOT NULL COMMENT '地理围栏校验: 1通过(<=阈值) 0偏离(>阈值)',
    is_mock_location  TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否演示/调试模拟定位: 0真实GPS 1模拟坐标',
    photo_urls        JSON            DEFAULT NULL COMMENT '加盖时间与网格水印后的现场照片相对URL数组(CHECK_OUT必填1~3张)',
    remark            VARCHAR(255)    DEFAULT NULL COMMENT '现场履约备注',
    created_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '打卡时间',
    PRIMARY KEY (id),
    KEY idx_fulfillment_order_action (order_id, action_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工单线下打卡定位与水印照片凭证表';

-- =========================================================================
-- 14. 服务双向评价与申诉表 (order_evaluation)
-- =========================================================================
CREATE TABLE order_evaluation (
    id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '评价主键ID',
    order_id           BIGINT UNSIGNED NOT NULL COMMENT '关联工单ID(一单唯一)',
    evaluator_user_id  BIGINT UNSIGNED DEFAULT NULL COMMENT '评价人用户ID(老人本人或代办子女；系统自动好评时为空)',
    elder_rating       TINYINT         NOT NULL COMMENT '服务质量星级评分(1~5星，<=2星自动触发风控)',
    elder_comment      VARCHAR(500)    DEFAULT NULL COMMENT '老人/子女文字评价',
    is_complaint       TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否主动发起异常申诉: 0否 1是',
    complaint_reason   VARCHAR(500)    DEFAULT NULL COMMENT '申诉原因详情',
    volunteer_feedback VARCHAR(500)    DEFAULT NULL COMMENT '志愿者对本次上门及老人状况的反向备注',
    is_auto_rated      TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否超时系统自动默认好评: 0人工评价 1超时自动',
    created_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价创建时间',
    updated_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_eval_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务双向评价与异常申诉表';

-- =========================================================================
-- 15. 异常工单人工复核记录表 (order_anomaly_review)
-- =========================================================================
CREATE TABLE order_anomaly_review (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '复核记录主键ID',
    order_id         BIGINT UNSIGNED NOT NULL COMMENT '关联异常工单ID',
    risk_types       JSON            NOT NULL COMMENT '触发风控类型数组(LOW_RATING/COMPLAINT/DURATION_SHORT/DURATION_LONG/GEOFENCE_EXCEED)',
    reviewer_user_id BIGINT UNSIGNED DEFAULT NULL COMMENT '复核管理员用户ID',
    decision         VARCHAR(24)     NOT NULL DEFAULT 'PENDING' COMMENT '裁定结论: PENDING待复核 / APPROVED_ORIGINAL原样通过 / APPROVED_ADJUSTED调时长通过 / REJECTED驳回判刷单',
    adjusted_minutes INT             DEFAULT NULL COMMENT '管理员核定有效时长(分钟，调时长通过时填写)',
    adjusted_coins   DECIMAL(10,2)   DEFAULT NULL COMMENT '管理员核定结算时间币(通过时填写)',
    review_comment   VARCHAR(500)    DEFAULT NULL COMMENT '复核意见与处理说明',
    reviewed_at      DATETIME        DEFAULT NULL COMMENT '复核裁定时间',
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '转入复核队列时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_anomaly_order_id (order_id),
    KEY idx_anomaly_decision (decision, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='异常工单人工复核裁定表';
```

---

### 3.4 域四：“时间银行”双指标账务与社区爱心驿站（4 张表）

```sql
-- =========================================================================
-- 16. 时间银行独立账户表 (time_bank_account)
-- 设计要点：
-- 1) 双可空唯一外键 user_id + elder_id：支持无手机老人独立账户与认领零迁移；
-- 2) 双指标单账本：time_coin_balance(可流通) 与 total_volunteer_hours(只增不减荣誉工时)；
-- 3) 双轨冻结：frozen_subsidy 与 frozen_coin 分离，防补贴套利；
-- 4) version 乐观锁保证并发记账零超扣。
-- =========================================================================
CREATE TABLE time_bank_account (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '账户主键ID',
    account_no              VARCHAR(32)     NOT NULL COMMENT '时间银行账号(如 TB202612140001)',
    user_id                 BIGINT UNSIGNED DEFAULT NULL COMMENT '关联用户账号ID(无手机老人为空，认领后回填)',
    elder_id                BIGINT UNSIGNED DEFAULT NULL COMMENT '关联老人健康档案ID(纯志愿者/子女为空)',
    time_coin_balance       DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '当前可用时间币余额(可消费/转赠/兑换)',
    frozen_coin             DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '在途工单预冻结的时间币金额',
    monthly_subsidy_balance DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '当月剩余社区公益补贴额度(仅本人抵扣服务，不可转赠)',
    frozen_subsidy          DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '在途工单预冻结的公益补贴额度',
    total_volunteer_hours   DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '累计志愿服务荣誉工时(小时，只增不减)',
    version                 INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开户时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_account_no (account_no),
    UNIQUE KEY uk_tb_user_id (user_id),
    UNIQUE KEY uk_tb_elder_id (elder_id),
    KEY idx_tb_volunteer_hours (total_volunteer_hours DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间银行双指标单账本账户表';

-- =========================================================================
-- 17. 时间银行不可篡改账务流水表 (time_bank_ledger) — Append-Only
-- =========================================================================
CREATE TABLE time_bank_ledger (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '流水主键ID',
    ledger_no               VARCHAR(36)     NOT NULL COMMENT '唯一账务流水号',
    biz_no                  VARCHAR(36)     NOT NULL COMMENT '关联业务单号(工单号/转赠批次号/兑换单号/补贴周期号)',
    account_id              BIGINT UNSIGNED NOT NULL COMMENT '所属时间银行账户ID',
    biz_type                VARCHAR(24)     NOT NULL COMMENT '业务类型: SUBSIDY_GRANT/SUBSIDY_RESET/ORDER_FREEZE/ORDER_UNFREEZE/ORDER_SETTLE_OUT/ORDER_SETTLE_IN/TRANSFER_OUT/TRANSFER_IN/MALL_EXCHANGE/MALL_REFUND',
    asset_type              VARCHAR(20)     NOT NULL COMMENT '资产维度: TIME_COIN时间币 / SUBSIDY公益补贴 / VOLUNTEER_HOURS荣誉工时',
    direction               VARCHAR(12)     NOT NULL COMMENT '变动方向: IN入账 / OUT支出 / FREEZE冻结 / UNFREEZE解冻',
    amount                  DECIMAL(10,2)   NOT NULL COMMENT '变动数额(恒为正数)',
    balance_before          DECIMAL(10,2)   NOT NULL COMMENT '变动前对应资产余额',
    balance_after           DECIMAL(10,2)   NOT NULL COMMENT '变动后对应资产余额',
    counterparty_account_id BIGINT UNSIGNED DEFAULT NULL COMMENT '交易对手方账户ID(转赠/工单结算时记录)',
    remark                  VARCHAR(255)    DEFAULT NULL COMMENT '流水摘要与留言',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记账时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ledger_no (ledger_no),
    KEY idx_ledger_account_created (account_id, created_at DESC),
    KEY idx_ledger_biz_no (biz_no),
    KEY idx_ledger_biz_type (biz_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间银行不可篡改账务流水表(严禁UPDATE/DELETE)';

-- =========================================================================
-- 18. 社区爱心驿站物资商品表 (mall_item)
-- =========================================================================
CREATE TABLE mall_item (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '物资主键ID',
    item_code      VARCHAR(32)     NOT NULL COMMENT '物资编码',
    item_name      VARCHAR(100)    NOT NULL COMMENT '物资/权益名称(如 5kg生态大米/电子血压计/社区理发券)',
    category       VARCHAR(32)     NOT NULL COMMENT '分类(米面粮油/健康器材/便民服务券)',
    image_url      VARCHAR(255)    DEFAULT NULL COMMENT '商品图片相对路径',
    required_coins DECIMAL(10,2)   NOT NULL COMMENT '兑换所需时间币',
    stock          INT             NOT NULL DEFAULT 0 COMMENT '当前可兑换库存',
    status         TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '上架状态: 1上架 0下架',
    description    VARCHAR(500)    DEFAULT NULL COMMENT '商品规格与领取说明',
    version        INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号(高并发兑换防超卖)',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mall_item_code (item_code),
    KEY idx_mall_item_status (status, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区爱心驿站兑换物资表';

-- =========================================================================
-- 19. 物资兑换与核销订单表 (mall_exchange_order)
-- =========================================================================
CREATE TABLE mall_exchange_order (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '兑换单主键ID',
    exchange_no VARCHAR(32)     NOT NULL COMMENT '兑换订单号(如 EXC202612140001)',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '兑换人用户ID',
    account_id  BIGINT UNSIGNED NOT NULL COMMENT '扣款时间银行账户ID',
    item_id     BIGINT UNSIGNED NOT NULL COMMENT '兑换物资ID',
    item_name   VARCHAR(100)    NOT NULL COMMENT '物资名称快照',
    quantity    INT             NOT NULL DEFAULT 1 COMMENT '兑换数量',
    total_coins DECIMAL(10,2)   NOT NULL COMMENT '合计消耗时间币',
    verify_code CHAR(8)         NOT NULL COMMENT '唯一8位字母数字核销码',
    status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING_VERIFY' COMMENT '状态: PENDING_VERIFY待核销 / VERIFIED已核销 / CANCELLED已撤单退币',
    verified_by BIGINT UNSIGNED DEFAULT NULL COMMENT '驿站核销操作人ID(管理员/网格员)',
    verified_at DATETIME        DEFAULT NULL COMMENT '核销领取时间',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单兑换时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_exchange_no (exchange_no),
    UNIQUE KEY uk_exchange_verify_code (verify_code),
    KEY idx_exchange_user_status (user_id, status, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='爱心驿站物资兑换与核销表';
```

---

### 3.5 域五：系统动态参数与隐私明文查阅审计（2 张表）

```sql
-- =========================================================================
-- 20. 系统动态参数配置表 (sys_config)
-- =========================================================================
CREATE TABLE sys_config (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置主键ID',
    config_key   VARCHAR(64)     NOT NULL COMMENT '配置键(唯一)',
    config_value VARCHAR(255)    NOT NULL COMMENT '配置值',
    config_group VARCHAR(32)     NOT NULL COMMENT '分组: DISPATCH_WEIGHT / RISK_CONTROL / SUBSIDY_RULE / ORDER_RULE',
    description  VARCHAR(255)    DEFAULT NULL COMMENT '配置项说明',
    updated_by   BIGINT UNSIGNED DEFAULT NULL COMMENT '最后修改人ID',
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_config_key (config_key),
    KEY idx_sys_config_group (config_group)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统动态业务参数配置表';

-- =========================================================================
-- 21. 老龄敏感数据明文查阅审计日志表 (sensitive_audit_log) — Append-Only
-- =========================================================================
CREATE TABLE sensitive_audit_log (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '审计日志主键ID',
    operator_user_id BIGINT UNSIGNED NOT NULL COMMENT '查阅人用户ID',
    operator_name    VARCHAR(64)     NOT NULL COMMENT '查阅人姓名快照',
    operator_role    VARCHAR(32)     NOT NULL COMMENT '查阅人角色编码',
    target_elder_id  BIGINT UNSIGNED NOT NULL COMMENT '被查阅老人档案ID',
    target_fields    JSON            NOT NULL COMMENT '被查阅敏感字段列表(如 ["idCard","phone","roomNo","chronicDiseases"])',
    reason           VARCHAR(255)    NOT NULL COMMENT '管理员填写的法定/业务查阅事由',
    client_ip        VARCHAR(64)     NOT NULL COMMENT '请求来源IP地址',
    request_uri      VARCHAR(255)    NOT NULL COMMENT '触发审计的API路径',
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '查阅发生时间',
    PRIMARY KEY (id),
    KEY idx_audit_target_elder (target_elder_id, created_at DESC),
    KEY idx_audit_operator (operator_user_id, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='敏感健康数据明文查阅强制审计表(严禁UPDATE/DELETE)';
```

---

## 4. `sys_config` 默认初始化参数基线

为保证算法可调参、风控可配置及补贴冷启动开箱即用，系统初始化阶段默认预置以下 12 条核心配置：

| `config_group` | `config_key` | 默认值 | 说明 |
| :--- | :--- | :---: | :--- |
| `DISPATCH_WEIGHT` | `dispatch.weight.distance` | `0.35` | 推荐算法地理距离维度权重 $w_1$ |
| `DISPATCH_WEIGHT` | `dispatch.weight.skill` | `0.30` | 推荐算法技能匹配维度权重 $w_2$ |
| `DISPATCH_WEIGHT` | `dispatch.weight.rating` | `0.20` | 推荐算法历史评分维度权重 $w_3$ |
| `DISPATCH_WEIGHT` | `dispatch.weight.load` | `0.15` | 推荐算法空闲负载维度权重 $w_4$ |
| `DISPATCH_WEIGHT` | `dispatch.max_distance_km` | `5.0` | 距离得分归一化上限半径 $d_{\max}$（公里） |
| `ORDER_RULE` | `order.volunteer.max_active` | `3` | 单名志愿者最大同时在途工单数 |
| `ORDER_RULE` | `order.auto_evaluate_hours` | `48` | 签出后超时自动默认好评小时数 |
| `RISK_CONTROL` | `risk.geofence_radius_meters` | `200` | 地理围栏合法半径（米） |
| `RISK_CONTROL` | `risk.min_duration_minutes` | `5` | 疑似刷单最短服务时长阈值（分钟） |
| `RISK_CONTROL` | `risk.max_duration_multiplier` | `3.0` | 疑似忘签退超时倍数阈值（相对预估时长） |
| `SUBSIDY_RULE` | `subsidy.monthly.normal_elder` | `20.00` | 普通高龄老人（≥75岁）月度公益补贴额度 |
| `SUBSIDY_RULE` | `subsidy.monthly.solitary` | `40.00` | 独居老人月度公益补贴额度 |
| `SUBSIDY_RULE` | `subsidy.monthly.disabled` | `60.00` | 半失能/全失能老人月度公益补贴额度（取最高档） |
