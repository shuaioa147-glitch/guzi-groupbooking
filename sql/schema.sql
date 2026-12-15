-- ==============================================================================
-- 《谷子拼团排表与合箱履约系统》数据库初始化脚本 (MySQL 8)
-- 共 10 张核心表，严格对应 7 大开发板块
-- ==============================================================================

CREATE DATABASE IF NOT EXISTS `guzi_group_buy` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `guzi_group_buy`;

-- ----------------------------
-- 【板块二】1. 团长/管理员表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `admin_leader` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username`    VARCHAR(32)  NOT NULL COMMENT '登录账号',
    `password`    VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    `nickname`    VARCHAR(32)  NOT NULL COMMENT '团长昵称/店铺名',
    `phone`       VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
    `role`        VARCHAR(16)  NOT NULL DEFAULT 'LEADER' COMMENT '角色: SUPER_ADMIN/LEADER',
    `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0禁用',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user` BIGINT       DEFAULT NULL COMMENT '创建人ID',
    `update_user` BIGINT       DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`  TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0正常 1已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='团长/管理员表';

-- ----------------------------
-- 【板块二】2. 买家/C端用户表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `buyer_user` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username`     VARCHAR(32)  NOT NULL COMMENT '登录账号/手机号',
    `password`     VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    `nickname`     VARCHAR(32)  NOT NULL COMMENT '买家圈名/CN',
    `avatar`       VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `credit_score` INT          NOT NULL DEFAULT 100 COMMENT '信用分(跑单扣分)',
    `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1正常 0拉黑',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`  BIGINT       DEFAULT NULL COMMENT '创建人ID',
    `update_user`  BIGINT       DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`   TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='买家用户表';

-- ----------------------------
-- 【板块二】3. 买家收货地址簿
-- ----------------------------
CREATE TABLE IF NOT EXISTS `buyer_address` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`        BIGINT       NOT NULL COMMENT '关联买家ID',
    `receiver_name`  VARCHAR(32)  NOT NULL COMMENT '收件人姓名',
    `receiver_phone` VARCHAR(20)  NOT NULL COMMENT '收件人手机号',
    `province`       VARCHAR(32)  NOT NULL COMMENT '省',
    `city`           VARCHAR(32)  NOT NULL COMMENT '市',
    `district`       VARCHAR(32)  NOT NULL COMMENT '区',
    `detail_address` VARCHAR(255) NOT NULL COMMENT '详细地址',
    `is_default`     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认: 1是 0否',
    `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`    BIGINT       DEFAULT NULL COMMENT '创建人ID',
    `update_user`    BIGINT       DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='买家收货地址簿';

-- ----------------------------
-- 【板块三】4. IP/作品分类表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `ip_category` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name`        VARCHAR(64) NOT NULL COMMENT 'IP名称(如排球少年、咒术回战)',
    `sort`        INT         NOT NULL DEFAULT 0 COMMENT '排序权重',
    `status`      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0停用',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user` BIGINT      DEFAULT NULL COMMENT '创建人ID',
    `update_user` BIGINT      DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`  TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='IP作品分类表';

-- ----------------------------
-- 【板块三】5. 拼团商品池主表(整盒强耦合容器)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `group_pool` (
    `id`                BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `category_id`       BIGINT        NOT NULL COMMENT '关联IP分类ID',
    `leader_id`         BIGINT        NOT NULL COMMENT '所属团长ID',
    `title`             VARCHAR(128)  NOT NULL COMMENT '拼团标题',
    `cover_image`       VARCHAR(255)  DEFAULT NULL COMMENT '封面图URL',
    `box_count`         INT           NOT NULL DEFAULT 1 COMMENT '开团盒数',
    `box_cost`          DECIMAL(10,2) NOT NULL COMMENT '进货总成本价(防亏本基准)',
    `deposit_rate`      DECIMAL(4,2)  NOT NULL DEFAULT 0.50 COMMENT '定金比例(0.50=50%, 1.00=全款)',
    `bind_ratio`        INT           NOT NULL DEFAULT 0 COMMENT '热捆冷配比(0不捆绑, 1=1热捆1冷)',
    `min_success_rate`  DECIMAL(4,2)  NOT NULL DEFAULT 0.85 COMMENT '成团阈值比例',
    `open_time`         DATETIME      NOT NULL COMMENT '开团抢坑时间',
    `close_time`        DATETIME      NOT NULL COMMENT '截团时间',
    `estimated_arrival` VARCHAR(32)   DEFAULT NULL COMMENT '预计到货月份(如2026-09)',
    `pool_status`       TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1预热中 2排表中 3已成团 4已流团 5已完结',
    `create_time`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`       BIGINT        DEFAULT NULL COMMENT '创建人ID',
    `update_user`       BIGINT        DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`        TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_category_status` (`category_id`, `pool_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='拼团商品池主表';

-- ----------------------------
-- 【板块三】6. 角色SKU表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `role_sku` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `pool_id`      BIGINT        NOT NULL COMMENT '关联拼团商品池ID',
    `role_name`    VARCHAR(64)   NOT NULL COMMENT '角色名称',
    `role_image`   VARCHAR(255)  DEFAULT NULL COMMENT '角色柄图URL',
    `heat_tag`     VARCHAR(16)   NOT NULL DEFAULT 'NORMAL' COMMENT '热度标签: HOT/NORMAL/COLD',
    `price`        DECIMAL(10,2) NOT NULL COMMENT '调价后单价',
    `total_slots`  INT           NOT NULL COMMENT '总坑位数',
    `locked_slots` INT           NOT NULL DEFAULT 0 COMMENT '已锁定坑位数',
    `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`  BIGINT        DEFAULT NULL COMMENT '创建人ID',
    `update_user`  BIGINT        DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`   TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    KEY `idx_pool_id` (`pool_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色SKU表';

-- ----------------------------
-- 【板块三】7. 团长敏感操作审计日志表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `audit_log` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `operator_id` BIGINT      NOT NULL COMMENT '操作团长ID',
    `action_type` VARCHAR(32) NOT NULL COMMENT '动作类型: UPDATE_PRICE/CONFIRM_POOL/ABORT_POOL/BATCH_ARRIVE',
    `target_id`   BIGINT      NOT NULL COMMENT '目标业务ID',
    `detail_json` TEXT        DEFAULT NULL COMMENT '变更详情JSON快照',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_operator_time` (`operator_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='团长敏感操作审计日志表';

-- ----------------------------
-- 【板块四】8. 认领明细表(核心枢纽表：快照+双轨状态+合箱关联)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `claim_item` (
    `id`                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `claim_no`            VARCHAR(32)   NOT NULL COMMENT '唯一认领单号',
    `pool_id`             BIGINT        NOT NULL COMMENT '关联拼团池ID',
    `sku_id`              BIGINT        NOT NULL COMMENT '关联角色SKU ID',
    `user_id`             BIGINT        NOT NULL COMMENT '关联买家ID',
    `pool_title`          VARCHAR(128)  NOT NULL COMMENT '拼团标题快照',
    `role_name`           VARCHAR(64)   NOT NULL COMMENT '角色名称快照',
    `role_image`          VARCHAR(255)  DEFAULT NULL COMMENT '角色图快照',
    `unit_price`          DECIMAL(10,2) NOT NULL COMMENT '成交单价快照',
    `deposit_amount`      DECIMAL(10,2) NOT NULL COMMENT '应付定金金额',
    `balance_amount`      DECIMAL(10,2) NOT NULL COMMENT '应付尾款金额',
    `queue_rank`          INT           NOT NULL DEFAULT 1 COMMENT '排表顺位',
    `deposit_expire_time` DATETIME      DEFAULT NULL COMMENT '定金支付截止时间',
    `fund_status`         TINYINT       NOT NULL DEFAULT 0 COMMENT '资金轨: 0待付定金 1已付定金 2货款已结清 3超时释放 4已退款',
    `physical_status`     TINYINT       NOT NULL DEFAULT 0 COMMENT '物理轨: 0预售未发 1国际转运中 2已到团长仓 3已合箱待发 4已发货 5已签收',
    `parcel_id`           BIGINT        DEFAULT NULL COMMENT '合箱包裹单ID(未合箱为NULL)',
    `create_time`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`         BIGINT        DEFAULT NULL COMMENT '创建人ID',
    `update_user`         BIGINT        DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`          TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_claim_no` (`claim_no`),
    KEY `idx_user_status` (`user_id`, `fund_status`, `physical_status`),
    KEY `idx_pool_sku` (`pool_id`, `sku_id`),
    KEY `idx_parcel_id` (`parcel_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认领明细表(核心枢纽表)';

-- ----------------------------
-- 【板块五】9. 统一资金流水表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `payment_record` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `pay_no`      VARCHAR(32)   NOT NULL COMMENT '唯一流水号(幂等键)',
    `user_id`     BIGINT        NOT NULL COMMENT '关联买家ID',
    `biz_type`    VARCHAR(20)   NOT NULL COMMENT 'DEPOSIT定金 / BALANCE尾款 / SHIPPING补邮 / REFUND退款',
    `biz_id`      BIGINT        NOT NULL COMMENT '业务ID(claim_item.id或shipping_parcel.id)',
    `amount`      DECIMAL(10,2) NOT NULL COMMENT '交易金额',
    `pay_status`  TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1已成功 2已关闭',
    `pay_time`    DATETIME      DEFAULT NULL COMMENT '支付/退款完成时间',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_pay_no` (`pay_no`),
    KEY `idx_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一资金流水表';

-- ----------------------------
-- 【板块六】10. 合箱补邮包裹单表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `shipping_parcel` (
    `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `parcel_no`       VARCHAR(32)   NOT NULL COMMENT '唯一包裹单号',
    `user_id`         BIGINT        NOT NULL COMMENT '关联买家ID',
    `item_count`      INT           NOT NULL COMMENT '合箱总件数',
    `shipping_fee`    DECIMAL(10,2) NOT NULL COMMENT '国内合并运费',
    `receiver_name`   VARCHAR(32)   NOT NULL COMMENT '收件人快照',
    `receiver_phone`  VARCHAR(20)   NOT NULL COMMENT '手机号快照',
    `full_address`    VARCHAR(255)  NOT NULL COMMENT '完整收货地址快照',
    `express_company` VARCHAR(32)   DEFAULT NULL COMMENT '快递公司',
    `tracking_no`     VARCHAR(64)   DEFAULT NULL COMMENT '快递单号',
    `parcel_status`   TINYINT       NOT NULL DEFAULT 0 COMMENT '0待付邮费 1待团长打包 2已发货 3已签收',
    `ship_time`       DATETIME      DEFAULT NULL COMMENT '发货时间',
    `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_user`     BIGINT        DEFAULT NULL COMMENT '创建人ID',
    `update_user`     BIGINT        DEFAULT NULL COMMENT '更新人ID',
    `is_deleted`      TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_parcel_no` (`parcel_no`),
    KEY `idx_user_status` (`user_id`, `parcel_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='合箱补邮包裹单表';
