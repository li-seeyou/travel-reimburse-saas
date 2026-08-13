-- ============================================================
-- 关账功能建表脚本（按 Java 实体字段对齐）
-- 表1: month_closing（月度关账记录）
-- 表2: finance_config（财务关账规则配置）
-- ============================================================
-- 注意：本脚本与 finance-settle-service/src/main/java/com/yuntu/finance/entity/
--   - MonthClosing.java
--   - FinanceConfig.java
-- 字段必须保持一致

-- 1. 月度关账记录表
DROP TABLE IF EXISTS month_closing;
CREATE TABLE month_closing (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    tenant_id       BIGINT       NOT NULL COMMENT '租户ID',
    close_month     VARCHAR(7)   NOT NULL COMMENT '关账月份，格式 YYYY-MM',
    is_closed       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已关账：0=未关账，1=已关账',
    closed_by       BIGINT       NULL COMMENT '关账人ID',
    closed_at       DATETIME     NULL COMMENT '关账时间',
    closed_remark   VARCHAR(500) NULL COMMENT '关账说明',
    reopen_by       BIGINT       NULL COMMENT '解账人ID',
    reopened_at     DATETIME     NULL COMMENT '解账时间',
    reopen_remark   VARCHAR(500) NULL COMMENT '解账原因',
    version         INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    is_deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_month (tenant_id, close_month),
    KEY idx_is_closed (is_closed),
    KEY idx_close_month (close_month)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '月度关账记录表';


-- 2. 财务关账规则配置表
DROP TABLE IF EXISTS finance_config;
CREATE TABLE finance_config (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    tenant_id         BIGINT      NOT NULL COMMENT '租户ID',
    close_day         INT         NOT NULL DEFAULT 28 COMMENT '每月关账日（1-31），默认28号',
    allow_reopen      TINYINT     NOT NULL DEFAULT 0 COMMENT '是否允许解账：0=否，1=是',
    allow_reopen_days INT         NOT NULL DEFAULT 5 COMMENT '关账后允许解账的天数',
    allow_post_submit TINYINT     NOT NULL DEFAULT 0 COMMENT '关账后是否允许提交新单据：0=否，1=是',
    updated_by        BIGINT      NULL COMMENT '最后修改人ID',
    updated_at        DATETIME    NULL COMMENT '最后修改时间',
    is_deleted        TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
    create_time       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_id (tenant_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '财务关账规则配置表';


-- ============================================================
-- 可选：插入测试数据（正式环境请删除或注释掉）
-- ============================================================
-- INSERT INTO month_closing (tenant_id, close_month, is_closed)
-- VALUES (1, '2026-07', 0);
--
-- INSERT INTO finance_config (tenant_id, close_day, allow_reopen, allow_reopen_days, allow_post_submit)
-- VALUES (1, 28, 1, 5, 0);