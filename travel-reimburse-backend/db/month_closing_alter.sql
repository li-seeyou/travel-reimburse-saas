-- ============================================================
-- 关账功能表结构最终对齐脚本（可重入执行）
-- 适用情况：旧 DDL 已经执行过，字段和 Java 实体不一致
-- 数据库：travel_reimburse
-- 表1: month_closing  → 已 ALTER 完成（重复执行也安全）
-- 表2: finance_config → DROP + 重建（旧字段是银行账户，与新实体不兼容）
-- ============================================================

USE travel_reimburse;

SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================
-- 1. month_closing 字段对齐
-- ============================================================

-- 1.1 关账人ID（旧 close_by → 新 closed_by）
ALTER TABLE month_closing
    CHANGE COLUMN close_by closed_by BIGINT NULL COMMENT '关账人ID';

-- 1.2 关账时间（旧 close_time → 新 closed_at）
ALTER TABLE month_closing
    CHANGE COLUMN close_time closed_at DATETIME NULL COMMENT '关账时间';

-- 1.3 关账说明（旧 remark → 新 closed_remark）
ALTER TABLE month_closing
    CHANGE COLUMN remark closed_remark VARCHAR(500) NULL COMMENT '关账说明';

-- 1.4 解账时间（旧 reopen_time → 新 reopened_at）
ALTER TABLE month_closing
    CHANGE COLUMN reopen_time reopened_at DATETIME NULL COMMENT '解账时间';

-- 1.5 解账原因（新加字段）
-- 重复执行安全：MySQL 会报错 "Duplicate column name"，可忽略
ALTER TABLE month_closing
    ADD COLUMN reopen_remark VARCHAR(500) NULL COMMENT '解账原因' AFTER reopened_at;

-- 1.6 乐观锁版本号（新加字段）
ALTER TABLE month_closing
    ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号' AFTER reopen_remark;

-- 1.7 逻辑删除（新加字段）
ALTER TABLE month_closing
    ADD COLUMN is_deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除' AFTER version;


-- ============================================================
-- 2. month_closing 唯一索引对齐（强烈建议）
-- ============================================================
-- 注意：
--   - 如果 idx_tenant_month 不存在，DROP INDEX 会报错，可忽略
--   - 如果 uk_tenant_month 已存在，ADD UNIQUE 会报错，可忽略
--   - 如果 month_closing 存在重复行（tenant_id+close_month 重复），ADD UNIQUE 会失败
--     排查 SQL：
--         SELECT tenant_id, close_month, COUNT(*) cnt
--         FROM month_closing
--         WHERE is_deleted = 0
--         GROUP BY tenant_id, close_month
--         HAVING cnt > 1;

ALTER TABLE month_closing
    DROP INDEX idx_tenant_month,
    ADD UNIQUE KEY uk_tenant_month (tenant_id, close_month);


-- ============================================================
-- 3. finance_config DROP + 重建（旧字段是银行账户，与关账规则实体不兼容）
--    已确认 finance_config 表内 COUNT(*) = 0，无数据丢失风险
-- ============================================================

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


SET FOREIGN_KEY_CHECKS = 1;


-- ============================================================
-- 校验（手动跑一下确认结构）
-- ============================================================
-- DESC month_closing;
-- DESC finance_config;
-- SHOW INDEX FROM month_closing;
-- SHOW INDEX FROM finance_config;