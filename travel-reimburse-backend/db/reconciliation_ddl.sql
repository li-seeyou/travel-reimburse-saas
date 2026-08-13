-- ============================================================
--  对账管理：企业银行卡表 + 流水台账
--  日期：2026-06-30
-- ============================================================

-- ----------------------------
-- Table structure for finance_company_bank_card
-- ----------------------------
DROP TABLE IF EXISTS `finance_company_bank_card`;
CREATE TABLE `finance_company_bank_card`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `card_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '银行卡号（明文存储，对账展示脱敏）',
  `card_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡名（如：基本户-工行XX支行）',
  `bank_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '银行名称（ICBC/CMB/ABC等）',
  `account_holder` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '持卡主体（公司名）',
  `balance` decimal(14, 2) NOT NULL DEFAULT 0.00 COMMENT '当前余额（冗余字段，便于查询展示）',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '0=停用 1=启用',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_card_no`(`tenant_id` ASC, `card_no` ASC) USING BTREE,
  INDEX `idx_status`(`tenant_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '企业银行卡表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for finance_bank_ledger
-- ----------------------------
DROP TABLE IF EXISTS `finance_bank_ledger`;
CREATE TABLE `finance_bank_ledger`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `card_id` bigint NOT NULL COMMENT '企业银行卡ID（finance_company_bank_card.id）',
  `card_no_snapshot` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡号快照（脱敏后）',
  `direction` tinyint NOT NULL COMMENT '1=收入 2=支出',
  `amount` decimal(12, 2) NOT NULL COMMENT '发生金额',
  `biz_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型：EXPENSE_PAYMENT=报销付款 / INCOME_OTHER=其他收入',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '关联业务ID（如 finance_payment.id）',
  `biz_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联业务单号',
  -- 员工收支方向
  `emp_id` bigint NULL DEFAULT NULL COMMENT '员工ID（用于员工收支汇总）',
  `emp_card_no_snapshot` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '员工银行卡号（脱敏后）',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `happened_time` datetime NOT NULL COMMENT '业务实际发生时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_card`(`tenant_id` ASC, `card_id` ASC, `happened_time` ASC) USING BTREE,
  INDEX `idx_emp`(`tenant_id` ASC, `emp_id` ASC, `happened_time` ASC) USING BTREE,
  INDEX `idx_biz`(`tenant_id` ASC, `biz_type` ASC, `biz_id` ASC) USING BTREE,
  -- 防"一笔付款多行流水"：(tenant_id, biz_type, biz_id, direction) 唯一
  UNIQUE INDEX `uk_payment_ledger`(`tenant_id` ASC, `biz_type` ASC, `biz_id` ASC, `direction` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '银行流水台账' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- finance_payment 增加 card_id 字段
-- ----------------------------
ALTER TABLE `finance_payment` ADD COLUMN `card_id` bigint NULL DEFAULT NULL COMMENT '付款使用的企业银行卡ID' AFTER `finance_emp_id`;
ALTER TABLE `finance_payment` ADD INDEX `idx_card`(`tenant_id`, `card_id`);

-- ----------------------------
-- 种子数据：示例企业卡（便于初次体验，可删除）
-- ----------------------------
INSERT INTO `finance_company_bank_card` (`tenant_id`, `card_no`, `card_name`, `bank_name`, `account_holder`, `balance`, `status`, `remark`) VALUES
(1, '6222021234567890123', '基本户-工商银行XXX支行', '工商银行', '云途科技有限公司', 500000.00, 1, '对公基本户'),
(1, '6228480000000000001', '结算户-农业银行', '农业银行', '云途科技有限公司', 200000.00, 1, '日常报销付款');
