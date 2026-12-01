-- =====================================================================
-- 测试专用 H2 内存库表结构（仅用于 Spring 上下文启动与集成测试，禁止用于生产）
-- 与 src/main/resources/db/migration/V1-V5 的字段全集对齐，去除 MySQL 方言：
--   ENGINE=InnoDB / CHARSET / COMMENT / ON UPDATE CURRENT_TIMESTAMP / SET NAMES 等 H2 不支持或不需要
-- 用途说明：OrderTimeoutManager 在 ApplicationReadyEvent 时会 selectList 查询 orders 表，
--   若无表结构会导致上下文加载失败；其余表为后续集成测试预留。
-- =====================================================================

-- 管理员用户表
CREATE TABLE IF NOT EXISTS admin_users (
    admin_id     bigint NOT NULL AUTO_INCREMENT,
    username     varchar(100) NOT NULL,
    password_hash varchar(255) NOT NULL,
    role_id      int NOT NULL,
    created_at   timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (admin_id),
    CONSTRAINT uk_admin_username UNIQUE (username)
);

-- 角色表
CREATE TABLE IF NOT EXISTS roles (
    role_id     int NOT NULL AUTO_INCREMENT,
    role_name   varchar(255) NOT NULL,
    description varchar(255) DEFAULT NULL,
    created_at  timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id)
);

-- 学校表
CREATE TABLE IF NOT EXISTS schools (
    school_id     bigint NOT NULL AUTO_INCREMENT,
    school_name   varchar(255) NOT NULL,
    school_code   varchar(50) DEFAULT NULL,
    location      varchar(255) NOT NULL,
    province      varchar(50) DEFAULT NULL,
    city          varchar(50) DEFAULT NULL,
    district      varchar(50) DEFAULT NULL,
    longitude     decimal(10,7) DEFAULT NULL,
    latitude      decimal(10,7) DEFAULT NULL,
    logo_url      varchar(500) DEFAULT NULL,
    contact_name  varchar(50) DEFAULT NULL,
    contact_phone varchar(20) DEFAULT NULL,
    locker_count  int DEFAULT 200,
    created_at    timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (school_id),
    CONSTRAINT uk_school_name UNIQUE (school_name)
);

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    user_id      bigint NOT NULL AUTO_INCREMENT,
    school_id    bigint DEFAULT NULL,
    phone_number varchar(20) NOT NULL,
    student_id   varchar(50) DEFAULT NULL,
    campus_card  varchar(50) DEFAULT NULL,
    password     varchar(255) NOT NULL,
    balance      decimal(10,2) DEFAULT 0.00,
    avatar       varchar(500) DEFAULT NULL,
    created_at   timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_user_phone UNIQUE (phone_number)
);

-- 用户移动端管理权限授权（与 smart_wash.sql 的 user_mobile_permissions 对齐）
CREATE TABLE IF NOT EXISTS user_mobile_permissions (
    id          bigint NOT NULL AUTO_INCREMENT,
    user_id     bigint NOT NULL,
    perm        varchar(64) NOT NULL,
    granted_by  bigint DEFAULT NULL,
    granted_at  datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_mobile_perm UNIQUE (user_id, perm)
);

-- 登录日志表（四端平台标识 + 项目渠道 + 登录结果，与 smart_wash.sql 的 login_log 对齐）
CREATE TABLE IF NOT EXISTS login_log (
    id           bigint NOT NULL AUTO_INCREMENT,
    user_id      bigint DEFAULT NULL,
    phone        varchar(100) DEFAULT NULL,
    platform     varchar(16) NOT NULL DEFAULT 'unknown',
    app_channel  varchar(16) NOT NULL DEFAULT 'unknown',
    app_version  varchar(64) DEFAULT NULL,
    ua           varchar(500) DEFAULT NULL,
    network_type varchar(16) NOT NULL DEFAULT 'unknown',
    ip           varchar(64) DEFAULT NULL,
    `result`     varchar(16) NOT NULL,
    created_at   timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

-- 寄存柜表
CREATE TABLE IF NOT EXISTS lockers (
    locker_id     bigint NOT NULL AUTO_INCREMENT,
    school_id     bigint NOT NULL,
    locker_number int NOT NULL,
    status        varchar(10) DEFAULT '0',
    last_used_at  datetime DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (locker_id)
);

-- 洗衣项目表
CREATE TABLE IF NOT EXISTS laundry_items (
    item_id     bigint NOT NULL AUTO_INCREMENT,
    item_name   varchar(255) NOT NULL,
    description varchar(255) DEFAULT NULL,
    created_at  timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    base_price  decimal(10,2) NOT NULL,
    PRIMARY KEY (item_id)
);

-- 优惠券模板表（含 V5 新增的限量字段 total_limit / issued_count）
CREATE TABLE IF NOT EXISTS coupon (
    coupon_id    bigint NOT NULL AUTO_INCREMENT,
    title        varchar(50) NOT NULL,
    description  varchar(100) DEFAULT NULL,
    discount     decimal(10,2) NOT NULL,
    threshold    decimal(10,2) NOT NULL,
    start_time   timestamp NOT NULL,
    end_time     timestamp NOT NULL,
    is_new_user  tinyint DEFAULT 0,
    status       varchar(10) DEFAULT 'active',
    created_at   timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at   timestamp DEFAULT CURRENT_TIMESTAMP,
    valid_days   int NOT NULL,
    total_limit  int DEFAULT NULL,
    issued_count int NOT NULL DEFAULT 0,
    PRIMARY KEY (coupon_id)
);

-- 订单表
CREATE TABLE IF NOT EXISTS orders (
    order_id         bigint NOT NULL AUTO_INCREMENT,
    user_id          bigint NOT NULL,
    school_id        bigint NOT NULL,
    locker_id        bigint DEFAULT NULL,
    laundry_items_id bigint NOT NULL,
    total_price      decimal(10,2) DEFAULT NULL,
    created_at       timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at       timestamp DEFAULT CURRENT_TIMESTAMP,
    status           varchar(10) DEFAULT '0',
    pickup_code      varchar(100) DEFAULT NULL,
    order_no         varchar(100) DEFAULT '',
    user_coupon_id   bigint DEFAULT NULL,
    pay_price        decimal(10,2) DEFAULT NULL,
    PRIMARY KEY (order_id)
);

-- 支付记录表（含 V4 新增的幂等键 out_trade_no）
CREATE TABLE IF NOT EXISTS payments (
    payment_id     bigint NOT NULL AUTO_INCREMENT,
    order_id       bigint NOT NULL,
    user_id        bigint NOT NULL,
    amount         decimal(10,2) NOT NULL,
    payment_method varchar(10) NOT NULL,
    out_trade_no   varchar(64) DEFAULT NULL,
    status         varchar(10) DEFAULT '0',
    paid_at        timestamp DEFAULT NULL,
    is_delete      tinyint NOT NULL DEFAULT 0,
    PRIMARY KEY (payment_id),
    CONSTRAINT uk_payments_out_trade_no UNIQUE (out_trade_no)
);

-- 充值记录表（含 V4 新增的 status 与幂等键 out_trade_no）
CREATE TABLE IF NOT EXISTS recharge_records (
    record_id     bigint NOT NULL AUTO_INCREMENT,
    user_id       bigint NOT NULL,
    amount        decimal(10,2) NOT NULL,
    recharge_time timestamp DEFAULT CURRENT_TIMESTAMP,
    recharge_type varchar(10) NOT NULL,
    status        varchar(10) DEFAULT '3',
    out_trade_no  varchar(64) DEFAULT NULL,
    is_delete     tinyint NOT NULL DEFAULT 0,
    PRIMARY KEY (record_id),
    CONSTRAINT uk_recharge_out_trade_no UNIQUE (out_trade_no)
);

-- 用户优惠券记录表（含 V5 的 (user_id, coupon_id) 唯一索引）
CREATE TABLE IF NOT EXISTS user_coupon (
    user_coupon_id bigint NOT NULL AUTO_INCREMENT,
    user_id        bigint NOT NULL,
    coupon_id      bigint NOT NULL,
    is_used        tinyint DEFAULT 0,
    used_at        timestamp DEFAULT NULL,
    received_at    timestamp DEFAULT CURRENT_TIMESTAMP,
    order_id       bigint DEFAULT NULL,
    expired_at     timestamp NOT NULL,
    PRIMARY KEY (user_coupon_id),
    CONSTRAINT uk_user_coupon UNIQUE (user_id, coupon_id)
);

-- 订单评价表（V2）
CREATE TABLE IF NOT EXISTS order_reviews (
    review_id  bigint NOT NULL AUTO_INCREMENT,
    order_id   bigint NOT NULL,
    user_id    bigint NOT NULL,
    rating     int NOT NULL,
    content    varchar(500) DEFAULT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (review_id)
);

-- 短码内核主表（工作台工具箱，字段全集对齐 smart_wash.sql 的 toolbox_short_code，去 MySQL 方言）
CREATE TABLE IF NOT EXISTS toolbox_short_code (
    id              bigint NOT NULL AUTO_INCREMENT,
    code            varchar(16) NOT NULL,
    content_type    tinyint DEFAULT 1,
    target          varchar(2048) DEFAULT NULL,
    content         text DEFAULT NULL,
    owner_user_id   bigint NOT NULL,
    is_public       tinyint DEFAULT 1,
    password_hash   varchar(64) DEFAULT NULL,
    burn_after_read tinyint DEFAULT 0,
    burned_at       datetime DEFAULT NULL,
    unlock_at       datetime DEFAULT NULL,
    expire_at       datetime DEFAULT NULL,
    max_visits      bigint DEFAULT NULL,
    click_count     bigint DEFAULT 0,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_code UNIQUE (code)
);

-- 短码访问明细表（与主表解耦，无外键）
CREATE TABLE IF NOT EXISTS toolbox_short_visit (
    id         bigint NOT NULL AUTO_INCREMENT,
    code       varchar(16) NOT NULL,
    ip_hash    varchar(8) DEFAULT NULL,
    user_agent varchar(512) DEFAULT NULL,
    referer    varchar(512) DEFAULT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

-- 占卜每日用量表（WebUserApiContractIntegrationTest 的 /admin/div/usage 端点验证用）
CREATE TABLE IF NOT EXISTS div_usage_daily (
    id              bigint NOT NULL AUTO_INCREMENT,
    stat_date       date NOT NULL,
    method          varchar(16) NOT NULL,
    record_count    int DEFAULT 0,
    interpret_count int DEFAULT 0,
    cache_hit_count int DEFAULT 0,
    blocked_count   int DEFAULT 0,
    tokens_in       bigint DEFAULT 0,
    tokens_out      bigint DEFAULT 0,
    active_users    int DEFAULT 0,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_date_method UNIQUE (stat_date, method)
);

-- 吃啥-菜谱分类表（DiningCategoryAdminControllerIntegrationTest 的 /admin/dining/categories 端点验证用）
CREATE TABLE IF NOT EXISTS dining_category (
    id         bigint NOT NULL AUTO_INCREMENT,
    name       varchar(32) NOT NULL,
    sort       int DEFAULT 100,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_category_name UNIQUE (name)
);

-- 吃啥-菜谱表（DiningRecipeAdminControllerIntegrationTest 的 /admin/dining/recipes 端点验证用）
-- ingredients 生产库为 MySQL JSON 类型，H2 用等价的 varchar 承载（MyBatis 两侧均按字符串映射）
CREATE TABLE IF NOT EXISTS dining_recipe (
    id                  bigint NOT NULL AUTO_INCREMENT,
    category_id         bigint DEFAULT NULL,
    name                varchar(64) NOT NULL,
    cover_object_key    varchar(255) DEFAULT NULL,
    ingredients         varchar(4096) DEFAULT NULL,
    steps               text DEFAULT NULL,
    calories_per_100g   decimal(8,2) DEFAULT NULL,
    calories_total      decimal(10,2) DEFAULT NULL,
    protein_g           decimal(6,2) DEFAULT NULL,
    fat_g               decimal(6,2) DEFAULT NULL,
    carbs_g             decimal(6,2) DEFAULT NULL,
    sodium_mg           decimal(8,2) DEFAULT NULL,
    source_key          varchar(64) DEFAULT NULL,
    source              varchar(16) NOT NULL DEFAULT 'ADMIN',
    status              tinyint NOT NULL DEFAULT 1,
    created_by_user_id  bigint DEFAULT NULL,
    created_by_admin_id bigint DEFAULT NULL,
    created_at          timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at          timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_recipe_source_key UNIQUE (source_key)
);

-- 吃啥-配料库表（菜谱导入 upsert / DiningIngredientAdminController 端点验证用；结构对齐 smart_wash.sql）
CREATE TABLE IF NOT EXISTS dining_ingredient (
    id         bigint NOT NULL AUTO_INCREMENT,
    name       varchar(32) NOT NULL,
    category   varchar(16) NOT NULL DEFAULT 'OTHER',
    allergen   varchar(32) DEFAULT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_ingredient_name UNIQUE (name)
);

-- 吃啥-配料别名表（同物异写归一到规范配料：精确 → 别名 → 新建）
CREATE TABLE IF NOT EXISTS dining_ingredient_alias (
    id            bigint NOT NULL AUTO_INCREMENT,
    alias_name    varchar(32) NOT NULL,
    ingredient_id bigint NOT NULL,
    created_at    timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_ingredient_alias_name UNIQUE (alias_name)
);

-- 吃啥-菜谱配料关联表（买菜清单聚合主数据源；uk 一菜一配料一行）
CREATE TABLE IF NOT EXISTS dining_recipe_ingredient (
    id            bigint NOT NULL AUTO_INCREMENT,
    recipe_id     bigint NOT NULL,
    ingredient_id bigint NOT NULL,
    amount_value  decimal(10,2) DEFAULT NULL,
    amount_unit   varchar(16) DEFAULT NULL,
    created_at    timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at    timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_recipe_ingredient UNIQUE (recipe_id, ingredient_id)
);

-- 用户饮食偏好表（忌口 + 热量/钠目标；一人一行）
CREATE TABLE IF NOT EXISTS user_dietary_preference (
    user_id        bigint NOT NULL,
    allergens      varchar(128) DEFAULT NULL,
    calorie_target int DEFAULT NULL,
    sodium_target  int DEFAULT NULL,
    created_at     timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at     timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id)
);

-- 吃啥-菜谱收藏表（uk_user_recipe 幂等闸门）
CREATE TABLE IF NOT EXISTS dining_recipe_favorite (
    id         bigint NOT NULL AUTO_INCREMENT,
    user_id    bigint NOT NULL,
    recipe_id  bigint NOT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_recipe_favorite UNIQUE (user_id, recipe_id)
);

-- 吃啥-点单订单表（WebDiningOrderControllerIntegrationTest 的 /web/auth/dining/orders 端点验证用）
-- shopping_list 生产库为 MySQL JSON 类型，H2 用等价 varchar 承载（MyBatis 两侧均按字符串映射）
-- status 取值：DRAFT 草稿 / FINISHED 已结束 / CANCELLED 已取消（发起者放弃）
CREATE TABLE IF NOT EXISTS dining_order (
    id              bigint NOT NULL AUTO_INCREMENT,
    title           varchar(64) NOT NULL,
    creator_user_id bigint NOT NULL,
    status          varchar(16) NOT NULL DEFAULT 'DRAFT',
    join_token      varchar(64) NOT NULL,
    version         int NOT NULL DEFAULT 0,
    shopping_list   varchar(4096) DEFAULT NULL,
    finished_at     timestamp DEFAULT NULL,
    cancelled_at    timestamp DEFAULT NULL,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_order_token UNIQUE (join_token)
);

-- 吃啥-点单订单成员表（uk order+user：一人一单一条，重复加入兜底裁决）
CREATE TABLE IF NOT EXISTS dining_order_member (
    id         bigint NOT NULL AUTO_INCREMENT,
    order_id   bigint NOT NULL,
    user_id    bigint NOT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_order_member UNIQUE (order_id, user_id)
);

-- 吃啥-点单定向邀请（uk order+inviter+invitee：同一单同一邀请人对同一被邀请人只发一次）
CREATE TABLE IF NOT EXISTS dining_order_invite (
    id          bigint NOT NULL AUTO_INCREMENT,
    order_id    bigint NOT NULL,
    inviter_id  bigint NOT NULL,
    invitee_id  bigint NOT NULL,
    status      varchar(16) NOT NULL DEFAULT 'INVITED',
    created_at  timestamp DEFAULT CURRENT_TIMESTAMP,
    joined_at   timestamp NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_order_inviter_invitee UNIQUE (order_id, inviter_id, invitee_id)
);

-- 吃啥-本单菜单表（uk order+recipe：一道菜在本单只出现一次）
CREATE TABLE IF NOT EXISTS dining_order_menu (
    id         bigint NOT NULL AUTO_INCREMENT,
    order_id   bigint NOT NULL,
    recipe_id  bigint NOT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_order_menu UNIQUE (order_id, recipe_id)
);

-- 吃啥-选菜记录表（uk order+recipe+user：一人一菜一条，取消即删行）
CREATE TABLE IF NOT EXISTS dining_order_item (
    id         bigint NOT NULL AUTO_INCREMENT,
    order_id   bigint NOT NULL,
    recipe_id  bigint NOT NULL,
    user_id    bigint NOT NULL,
    note       varchar(128) DEFAULT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_dining_order_item UNIQUE (order_id, recipe_id, user_id)
);

-- 站内信主表（12 号票：DINING_JOIN/DINING_FINISH 定向通知落库验证用；结构对齐 smart_wash.sql）
CREATE TABLE IF NOT EXISTS notice (
    id               bigint NOT NULL AUTO_INCREMENT,
    title            varchar(100) NOT NULL,
    content          text NOT NULL,
    type             varchar(20) NOT NULL,
    deep_link        varchar(512) DEFAULT NULL,
    user_id          bigint DEFAULT NULL,
    creator_admin_id bigint DEFAULT NULL,
    created_at       timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

-- 站内信已读账本（懒创建 + uk 幂等；12 号票验证定向通知未读数口径时按需使用）
CREATE TABLE IF NOT EXISTS notice_read (
    id        bigint NOT NULL AUTO_INCREMENT,
    user_id   bigint NOT NULL,
    notice_id bigint NOT NULL,
    read_at   timestamp NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_notice UNIQUE (user_id, notice_id)
);

-- 物品标签明细表（一物一码 M2，主记录复用 toolbox_short_code content_type=8）
CREATE TABLE IF NOT EXISTS toolbox_asset_tag (
    id              bigint NOT NULL AUTO_INCREMENT,
    code            varchar(16) NOT NULL,
    item_name       varchar(64) NOT NULL,
    item_desc       varchar(256) DEFAULT NULL,
    contact_cipher  varchar(512) DEFAULT NULL,
    status          tinyint DEFAULT 0,
    last_scanned_at datetime DEFAULT NULL,
    created_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at      timestamp DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_tag_code UNIQUE (code)
);
