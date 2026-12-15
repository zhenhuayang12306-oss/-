-- =========================================================================
-- 基于 Spring Boot 3 的智慧社区居家养老互助服务系统
-- MySQL 8.0 全量物理建表脚本（21 张核心业务表）
-- 严格对齐 docs/specs/database-schema.md 与 docs/diagrams/06-er-diagram.mmd
-- =========================================================================

CREATE DATABASE IF NOT EXISTS smart_eldercare
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE smart_eldercare;

-- 1. 系统用户账号表
CREATE TABLE IF NOT EXISTS sys_user (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户主键ID',
    username        VARCHAR(64)     NOT NULL COMMENT '登录账号(唯一)',
    password_hash   VARCHAR(100)    NOT NULL COMMENT 'BCrypt加密密码哈希',
    real_name       VARCHAR(64)     NOT NULL COMMENT '真实姓名',
    phone           VARCHAR(20)     NOT NULL COMMENT '手机号(唯一)',
    avatar_url      VARCHAR(255)    DEFAULT NULL COMMENT '头像访问路径',
    gender          TINYINT         NOT NULL DEFAULT 0 COMMENT '性别: 0未知 1男 2女',
    grid_id         BIGINT UNSIGNED DEFAULT NULL COMMENT '所属/负责社区网格ID',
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

-- 2. 系统角色表
CREATE TABLE IF NOT EXISTS sys_role (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色主键ID',
    role_code   VARCHAR(32)     NOT NULL COMMENT '角色编码',
    role_name   VARCHAR(64)     NOT NULL COMMENT '角色中文名称',
    description VARCHAR(255)    DEFAULT NULL COMMENT '角色职责说明',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RBAC系统角色表';

-- 3. 菜单与按钮权限表
CREATE TABLE IF NOT EXISTS sys_permission (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '权限主键ID',
    parent_id  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父级权限ID(0为顶级)',
    perm_code  VARCHAR(64)     NOT NULL COMMENT '权限标识码',
    perm_name  VARCHAR(64)     NOT NULL COMMENT '权限/菜单名称',
    perm_type  VARCHAR(16)     NOT NULL COMMENT '类型: MENU菜单 BUTTON按钮 API接口',
    route_path VARCHAR(128)    DEFAULT NULL COMMENT '前端路由路径',
    icon       VARCHAR(64)     DEFAULT NULL COMMENT '前端图标名称',
    sort_order INT             NOT NULL DEFAULT 0 COMMENT '展示排序号',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (perm_code),
    KEY idx_sys_permission_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RBAC菜单与按钮权限表';

-- 4. 用户-角色多对多关联表
CREATE TABLE IF NOT EXISTS sys_user_role (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联主键ID',
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    role_id    BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '授权时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_user_role_role_id (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户与角色关联表(支持复合角色)';

-- 5. 角色-权限多对多关联表
CREATE TABLE IF NOT EXISTS sys_role_permission (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联主键ID',
    role_id       BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
    permission_id BIGINT UNSIGNED NOT NULL COMMENT '权限ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_id, permission_id),
    KEY idx_role_perm_pid (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色与权限关联表';

-- 6. 社区网格表
CREATE TABLE IF NOT EXISTS community_grid (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '网格主键ID',
    grid_code   VARCHAR(32)     NOT NULL COMMENT '网格编码',
    grid_name   VARCHAR(64)     NOT NULL COMMENT '网格名称',
    center_lat  DECIMAL(10,6)   NOT NULL COMMENT '网格中心纬度(WGS84)',
    center_lng  DECIMAL(10,6)   NOT NULL COMMENT '网格中心经度(WGS84)',
    description VARCHAR(255)    DEFAULT NULL COMMENT '网格覆盖范围描述',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_grid_code (grid_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区网格划分与中心坐标表';

-- 7. 社区楼栋表
CREATE TABLE IF NOT EXISTS community_building (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '楼栋主键ID',
    grid_id        BIGINT UNSIGNED NOT NULL COMMENT '所属社区网格ID',
    building_name  VARCHAR(64)     NOT NULL COMMENT '楼栋名称',
    address_detail VARCHAR(128)    NOT NULL COMMENT '楼栋标准地址(不含室号)',
    lat            DECIMAL(10,6)   NOT NULL COMMENT '楼栋精确纬度',
    lng            DECIMAL(10,6)   NOT NULL COMMENT '楼栋精确经度',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_building_grid_id (grid_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区楼栋精确坐标表';

-- 8. 老人健康档案主表
CREATE TABLE IF NOT EXISTS elder_profile (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '老人档案主键ID',
    user_id                 BIGINT UNSIGNED DEFAULT NULL COMMENT '关联登录账号ID(无手机老人为空)',
    name                    VARCHAR(64)     NOT NULL COMMENT '老人姓名',
    gender                  TINYINT         NOT NULL DEFAULT 1 COMMENT '性别: 1男 2女',
    birth_date              DATE            NOT NULL COMMENT '出生日期',
    age                     INT             NOT NULL COMMENT '年龄',
    id_card                 VARCHAR(32)     NOT NULL COMMENT '身份证号(敏感字段)',
    phone                   VARCHAR(20)     DEFAULT NULL COMMENT '老人或座机联系电话(敏感字段)',
    grid_id                 BIGINT UNSIGNED NOT NULL COMMENT '所属社区网格ID',
    building_id             BIGINT UNSIGNED NOT NULL COMMENT '所属楼栋ID',
    room_no                 VARCHAR(64)     NOT NULL COMMENT '详细门牌室号(敏感字段)',
    is_solitary             TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否独居老人: 0否 1是',
    disability_level        TINYINT         NOT NULL DEFAULT 0 COMMENT '失能等级: 0自理 1半失能 2全失能',
    chronic_diseases        VARCHAR(500)    DEFAULT NULL COMMENT '慢病史/照护注意事项(敏感字段)',
    emergency_contact_name  VARCHAR(64)     DEFAULT NULL COMMENT '紧急联系人姓名',
    emergency_contact_phone VARCHAR(20)     DEFAULT NULL COMMENT '紧急联系人电话',
    created_by              BIGINT UNSIGNED NOT NULL COMMENT '建档操作人ID',
    deleted                 TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0未删除 1已删除',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建档时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_elder_id_card (id_card),
    UNIQUE KEY uk_elder_user_id (user_id),
    KEY idx_elder_grid_building (grid_id, building_id),
    KEY idx_elder_care_tags (is_solitary, disability_level, age)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='独立老人健康档案表(支持无账号老人)';

-- 9. 亲情关系绑定表
CREATE TABLE IF NOT EXISTS family_elder_bind (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '绑定主键ID',
    family_user_id BIGINT UNSIGNED NOT NULL COMMENT '子女/家属用户ID',
    elder_id       BIGINT UNSIGNED NOT NULL COMMENT '绑定的老人档案ID',
    relation_type  VARCHAR(32)     NOT NULL COMMENT '亲属关系',
    bind_status    VARCHAR(16)     NOT NULL DEFAULT 'APPROVED' COMMENT '绑定状态: PENDING/APPROVED/REJECTED',
    verify_method  VARCHAR(32)     NOT NULL COMMENT '核验方式: ID_CARD_LAST4/GRID_APPROVAL',
    verified_by    BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人ID',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_family_elder (family_user_id, elder_id),
    KEY idx_bind_elder_id (elder_id),
    KEY idx_bind_status (bind_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='子女家属与老人档案亲情绑定表';

-- 10. 志愿者专业画像表
CREATE TABLE IF NOT EXISTS volunteer_profile (
    id                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '志愿者画像主键ID',
    user_id               BIGINT UNSIGNED NOT NULL COMMENT '关联sys_user.id',
    skill_tags            JSON            NOT NULL COMMENT '专业技能标签JSON数组',
    home_grid_id          BIGINT UNSIGNED NOT NULL COMMENT '常驻社区网格ID',
    home_lat              DECIMAL(10,6)   NOT NULL COMMENT '常驻位置纬度',
    home_lng              DECIMAL(10,6)   NOT NULL COMMENT '常驻位置经度',
    avg_rating            DECIMAL(3,2)    NOT NULL DEFAULT 5.00 COMMENT '历史服务综合平均评分',
    completed_order_count INT             NOT NULL DEFAULT 0 COMMENT '累计完单总数',
    active_order_count    INT             NOT NULL DEFAULT 0 COMMENT '当前在途工单数',
    violation_count       INT             NOT NULL DEFAULT 0 COMMENT '异常刷单/违约扣分次数',
    star_level            TINYINT         NOT NULL DEFAULT 1 COMMENT '荣誉星级(1~5星)',
    available_status      TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '接单状态: 1可接单 0暂停接单',
    created_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_volunteer_user_id (user_id),
    KEY idx_volunteer_dispatch (available_status, active_order_count, home_grid_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='志愿者专业技能与调度画像表';

-- 11. 助老服务类目配置表
CREATE TABLE IF NOT EXISTS service_category (
    id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '服务类目主键ID',
    category_code      VARCHAR(32)     NOT NULL COMMENT '类目编码',
    category_name      VARCHAR(64)     NOT NULL COMMENT '类目名称',
    required_skill_tag VARCHAR(32)     DEFAULT NULL COMMENT '推荐匹配的专业技能标签',
    base_hours         DECIMAL(4,2)    NOT NULL DEFAULT 1.00 COMMENT '默认预估基础时长(小时)',
    difficulty_factor  DECIMAL(3,2)    NOT NULL DEFAULT 1.00 COMMENT '服务难度折算系数',
    is_home_shortcut   TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否展示于长辈模式四大金刚区',
    icon               VARCHAR(64)     DEFAULT NULL COMMENT '类目图标标识',
    sort_order         INT             NOT NULL DEFAULT 0 COMMENT '展示顺序',
    status             TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '启用状态: 1启用 0停用',
    created_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='助老服务类目与计价难度系数表';

-- 12. 助老服务工单核心表
CREATE TABLE IF NOT EXISTS service_order (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '工单主键ID',
    order_no                VARCHAR(32)     NOT NULL COMMENT '业务工单编号',
    elder_id                BIGINT UNSIGNED NOT NULL COMMENT '受益老人档案ID',
    category_id             BIGINT UNSIGNED NOT NULL COMMENT '服务类目ID',
    order_channel           VARCHAR(16)     NOT NULL COMMENT '下单渠道: ELDER_SELF/FAMILY_PROXY/GRID_PROXY',
    creator_user_id         BIGINT UNSIGNED NOT NULL COMMENT '实际发起/代办人用户ID',
    volunteer_user_id       BIGINT UNSIGNED DEFAULT NULL COMMENT '接单/指派志愿者用户ID',
    dispatch_mode           VARCHAR(16)     DEFAULT NULL COMMENT '撮合方式: POOL_GRAB/SMART_DISPATCH',
    urgency_level           VARCHAR(16)     NOT NULL DEFAULT 'NORMAL' COMMENT '紧急程度: NORMAL/URGENT',
    service_grid_id         BIGINT UNSIGNED NOT NULL COMMENT '服务地点网格ID快照',
    service_building_id     BIGINT UNSIGNED NOT NULL COMMENT '服务地点楼栋ID快照',
    service_room_no         VARCHAR(64)     NOT NULL COMMENT '服务详细门牌号快照(敏感字段)',
    service_lat             DECIMAL(10,6)   NOT NULL COMMENT '服务楼栋纬度快照',
    service_lng             DECIMAL(10,6)   NOT NULL COMMENT '服务楼栋经度快照',
    appointment_time        DATETIME        NOT NULL COMMENT '预约上门时间',
    remark                  VARCHAR(500)    DEFAULT NULL COMMENT '需求备注说明',
    estimated_hours         DECIMAL(4,2)    NOT NULL COMMENT '预估服务时长(小时)',
    difficulty_factor       DECIMAL(3,2)    NOT NULL COMMENT '服务难度系数快照',
    estimated_coins         DECIMAL(10,2)   NOT NULL COMMENT '预估总时间币',
    frozen_subsidy_amount   DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '本单预冻结公益补贴额度',
    frozen_coin_amount      DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '本单预冻结个人时间币',
    actual_minutes          INT             DEFAULT NULL COMMENT '实际服务时长(分钟)',
    settled_coins           DECIMAL(10,2)   DEFAULT NULL COMMENT '最终核定结算时间币',
    status                  VARCHAR(24)     NOT NULL DEFAULT 'PENDING' COMMENT '工单状态(8枚举)',
    risk_flag               TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否触发异常风控拦截',
    risk_reasons            JSON            DEFAULT NULL COMMENT '触发的风控原因数组',
    dispatch_score_snapshot JSON            DEFAULT NULL COMMENT '智能推荐派单4维度可解释打分明细快照',
    version                 INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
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

-- 13. 工单履约打卡与水印凭证表
CREATE TABLE IF NOT EXISTS order_fulfillment_log (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '打卡日志主键ID',
    order_id          BIGINT UNSIGNED NOT NULL COMMENT '所属工单ID',
    volunteer_user_id BIGINT UNSIGNED NOT NULL COMMENT '打卡志愿者用户ID',
    action_type       VARCHAR(16)     NOT NULL COMMENT '打卡动作: CHECK_IN/CHECK_OUT',
    lat               DECIMAL(10,6)   NOT NULL COMMENT '打卡采集纬度',
    lng               DECIMAL(10,6)   NOT NULL COMMENT '打卡采集经度',
    distance_meters   DECIMAL(10,2)   NOT NULL COMMENT '与目标楼栋的Haversine球面距离(米)',
    geofence_passed   TINYINT(1)      NOT NULL COMMENT '地理围栏校验: 1通过 0偏离',
    is_mock_location  TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否演示模拟定位',
    photo_urls        JSON            DEFAULT NULL COMMENT '加盖水印后的现场照片相对URL数组',
    remark            VARCHAR(255)    DEFAULT NULL COMMENT '现场履约备注',
    created_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '打卡时间',
    PRIMARY KEY (id),
    KEY idx_fulfillment_order_action (order_id, action_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工单线下打卡定位与水印照片凭证表';

-- 14. 服务双向评价与申诉表
CREATE TABLE IF NOT EXISTS order_evaluation (
    id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '评价主键ID',
    order_id           BIGINT UNSIGNED NOT NULL COMMENT '关联工单ID',
    evaluator_user_id  BIGINT UNSIGNED DEFAULT NULL COMMENT '评价人用户ID',
    elder_rating       TINYINT         NOT NULL COMMENT '服务质量星级评分(1~5星)',
    elder_comment      VARCHAR(500)    DEFAULT NULL COMMENT '老人/子女文字评价',
    is_complaint       TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否主动发起异常申诉',
    complaint_reason   VARCHAR(500)    DEFAULT NULL COMMENT '申诉原因详情',
    volunteer_feedback VARCHAR(500)    DEFAULT NULL COMMENT '志愿者反向备注',
    is_auto_rated      TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否超时系统自动默认好评',
    created_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价创建时间',
    updated_at         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_eval_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务双向评价与异常申诉表';

-- 15. 异常工单人工复核记录表
CREATE TABLE IF NOT EXISTS order_anomaly_review (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '复核记录主键ID',
    order_id         BIGINT UNSIGNED NOT NULL COMMENT '关联异常工单ID',
    risk_types       JSON            NOT NULL COMMENT '触发风控类型数组',
    reviewer_user_id BIGINT UNSIGNED DEFAULT NULL COMMENT '复核管理员用户ID',
    decision         VARCHAR(24)     NOT NULL DEFAULT 'PENDING' COMMENT '裁定结论: PENDING/APPROVED_ORIGINAL/APPROVED_ADJUSTED/REJECTED',
    adjusted_minutes INT             DEFAULT NULL COMMENT '管理员核定有效时长(分钟)',
    adjusted_coins   DECIMAL(10,2)   DEFAULT NULL COMMENT '管理员核定结算时间币',
    review_comment   VARCHAR(500)    DEFAULT NULL COMMENT '复核意见与处理说明',
    reviewed_at      DATETIME        DEFAULT NULL COMMENT '复核裁定时间',
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '转入复核队列时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_anomaly_order_id (order_id),
    KEY idx_anomaly_decision (decision, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='异常工单人工复核裁定表';

-- 16. 时间银行独立账户表
CREATE TABLE IF NOT EXISTS time_bank_account (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '账户主键ID',
    account_no              VARCHAR(32)     NOT NULL COMMENT '时间银行账号',
    user_id                 BIGINT UNSIGNED DEFAULT NULL COMMENT '关联用户账号ID(无手机老人为空)',
    elder_id                BIGINT UNSIGNED DEFAULT NULL COMMENT '关联老人健康档案ID',
    time_coin_balance       DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '当前可用时间币余额',
    frozen_coin             DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '在途工单预冻结时间币',
    monthly_subsidy_balance DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '当月剩余社区公益补贴额度',
    frozen_subsidy          DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '在途工单预冻结公益补贴额度',
    total_volunteer_hours   DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '累计志愿服务荣誉工时(只增不减)',
    version                 INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开户时间',
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_account_no (account_no),
    UNIQUE KEY uk_tb_user_id (user_id),
    UNIQUE KEY uk_tb_elder_id (elder_id),
    KEY idx_tb_volunteer_hours (total_volunteer_hours DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间银行双指标单账本账户表';

-- 17. 时间银行不可篡改账务流水表 (Append-Only)
CREATE TABLE IF NOT EXISTS time_bank_ledger (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '流水主键ID',
    ledger_no               VARCHAR(36)     NOT NULL COMMENT '唯一账务流水号',
    biz_no                  VARCHAR(36)     NOT NULL COMMENT '关联业务单号',
    account_id              BIGINT UNSIGNED NOT NULL COMMENT '所属时间银行账户ID',
    biz_type                VARCHAR(24)     NOT NULL COMMENT '业务类型',
    asset_type              VARCHAR(20)     NOT NULL COMMENT '资产维度: TIME_COIN/SUBSIDY/VOLUNTEER_HOURS',
    direction               VARCHAR(12)     NOT NULL COMMENT '变动方向: IN/OUT/FREEZE/UNFREEZE',
    amount                  DECIMAL(10,2)   NOT NULL COMMENT '变动数额',
    balance_before          DECIMAL(10,2)   NOT NULL COMMENT '变动前余额',
    balance_after           DECIMAL(10,2)   NOT NULL COMMENT '变动后余额',
    counterparty_account_id BIGINT UNSIGNED DEFAULT NULL COMMENT '交易对手方账户ID',
    remark                  VARCHAR(255)    DEFAULT NULL COMMENT '流水摘要与留言',
    created_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记账时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ledger_no (ledger_no),
    KEY idx_ledger_account_created (account_id, created_at DESC),
    KEY idx_ledger_biz_no (biz_no),
    KEY idx_ledger_biz_type (biz_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='时间银行不可篡改账务流水表';

-- 18. 社区爱心驿站物资商品表
CREATE TABLE IF NOT EXISTS mall_item (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '物资主键ID',
    item_code      VARCHAR(32)     NOT NULL COMMENT '物资编码',
    item_name      VARCHAR(100)    NOT NULL COMMENT '物资/权益名称',
    category       VARCHAR(32)     NOT NULL COMMENT '分类',
    image_url      VARCHAR(255)    DEFAULT NULL COMMENT '商品图片相对路径',
    required_coins DECIMAL(10,2)   NOT NULL COMMENT '兑换所需时间币',
    stock          INT             NOT NULL DEFAULT 0 COMMENT '当前可兑换库存',
    status         TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '上架状态: 1上架 0下架',
    description    VARCHAR(500)    DEFAULT NULL COMMENT '商品规格与领取说明',
    version        INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mall_item_code (item_code),
    KEY idx_mall_item_status (status, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社区爱心驿站兑换物资表';

-- 19. 物资兑换与核销订单表
CREATE TABLE IF NOT EXISTS mall_exchange_order (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '兑换单主键ID',
    exchange_no VARCHAR(32)     NOT NULL COMMENT '兑换订单号',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '兑换人用户ID',
    account_id  BIGINT UNSIGNED NOT NULL COMMENT '扣款时间银行账户ID',
    item_id     BIGINT UNSIGNED NOT NULL COMMENT '兑换物资ID',
    item_name   VARCHAR(100)    NOT NULL COMMENT '物资名称快照',
    quantity    INT             NOT NULL DEFAULT 1 COMMENT '兑换数量',
    total_coins DECIMAL(10,2)   NOT NULL COMMENT '合计消耗时间币',
    verify_code CHAR(8)         NOT NULL COMMENT '唯一8位字母数字核销码',
    status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING_VERIFY' COMMENT '状态: PENDING_VERIFY/VERIFIED/CANCELLED',
    verified_by BIGINT UNSIGNED DEFAULT NULL COMMENT '驿站核销操作人ID',
    verified_at DATETIME        DEFAULT NULL COMMENT '核销领取时间',
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单兑换时间',
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_exchange_no (exchange_no),
    UNIQUE KEY uk_exchange_verify_code (verify_code),
    KEY idx_exchange_user_status (user_id, status, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='爱心驿站物资兑换与核销表';

-- 20. 系统动态参数配置表
CREATE TABLE IF NOT EXISTS sys_config (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置主键ID',
    config_key   VARCHAR(64)     NOT NULL COMMENT '配置键(唯一)',
    config_value VARCHAR(255)    NOT NULL COMMENT '配置值',
    config_group VARCHAR(32)     NOT NULL COMMENT '分组',
    description  VARCHAR(255)    DEFAULT NULL COMMENT '配置项说明',
    updated_by   BIGINT UNSIGNED DEFAULT NULL COMMENT '最后修改人ID',
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_config_key (config_key),
    KEY idx_sys_config_group (config_group)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统动态业务参数配置表';

-- 21. 老龄敏感数据明文查阅审计日志表 (Append-Only)
CREATE TABLE IF NOT EXISTS sensitive_audit_log (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '审计日志主键ID',
    operator_user_id BIGINT UNSIGNED NOT NULL COMMENT '查阅人用户ID',
    operator_name    VARCHAR(64)     NOT NULL COMMENT '查阅人姓名快照',
    operator_role    VARCHAR(32)     NOT NULL COMMENT '查阅人角色编码',
    target_elder_id  BIGINT UNSIGNED NOT NULL COMMENT '被查阅老人档案ID',
    target_fields    JSON            NOT NULL COMMENT '被查阅敏感字段列表',
    reason           VARCHAR(255)    NOT NULL COMMENT '管理员填写的法定/业务查阅事由',
    client_ip        VARCHAR(64)     NOT NULL COMMENT '请求来源IP地址',
    request_uri      VARCHAR(255)    NOT NULL COMMENT '触发审计的API路径',
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '查阅发生时间',
    PRIMARY KEY (id),
    KEY idx_audit_target_elder (target_elder_id, created_at DESC),
    KEY idx_audit_operator (operator_user_id, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='敏感健康数据明文查阅强制审计表';
