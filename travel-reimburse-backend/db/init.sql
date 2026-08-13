-- ============================================================
-- travel_reimburse 数据库统一初始化脚本（init.sql）
-- ============================================================
-- 说明：
--   1. 本脚本是 db/ 目录下唯一入口，执行后将建立完整的 21 张表 + 全部种子数据
--   2. 表结构来源：
--        travel_reimburse.sql       — 17 张核心表（最新 schema，含 sys_notification）
--        month_closing_ddl.sql      — 2 张表（month_closing / finance_config）
--        reconciliation_ddl.sql     — 2 张表（finance_company_bank_card / finance_bank_ledger）
--   3. 种子数据来源：travel_reimburse_data.sql（INSERT 语句）
--   4. 历史 ALTER 补丁（travel_reimburse.sql 末尾的 finance_payment 字段补丁、
--      reconciliation_ddl.sql 末尾的 finance_payment.card_id 补丁、month_closing_alter.sql）
--      已废弃，相关字段已直接写入 CREATE TABLE 定义
--   5. 其他 check_*/verify_*/fix_*/cleanup_*/simulate_*/statistics_test_data/expense_bill.sql
--      等文件为调试/验证脚本，不合并，保留原文件不动
--   6. 执行方式：
--        mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
--        mysql -u root -p travel_reimburse < db/init.sql
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================
-- 一、表结构（共 21 张表）
-- ============================================================

-- ----------------------------
-- Table structure for audit_record
-- ----------------------------
DROP TABLE IF EXISTS `audit_record`;
CREATE TABLE `audit_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `bill_id` bigint NULL DEFAULT NULL COMMENT '报销单ID',
  `travel_id` bigint NULL DEFAULT NULL COMMENT '出差申请ID',
  `biz_type` tinyint NULL DEFAULT NULL COMMENT '业务类型：1报销单 2出差申请',
  `bill_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '单据编号',
  `emp_name` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '申请人姓名',
  `dept_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '所属部门',
  `total_amount` decimal(12, 2) NULL DEFAULT NULL COMMENT '金额',
  `travel_addr` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '出差地点',
  `audit_emp_id` bigint NULL DEFAULT NULL COMMENT '审批人员工ID',
  `audit_emp_name` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审批人姓名',
  `audit_level` tinyint NULL DEFAULT NULL COMMENT '1部门主管 2财务 3总经理',
  `audit_result` tinyint NULL DEFAULT NULL COMMENT '1同意 2驳回（NULL表示待审批）',
  `audit_opinion` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审批意见',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审批时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `dept_id` bigint NULL DEFAULT NULL COMMENT '提交人所属部门ID',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_bill`(`tenant_id` ASC, `bill_id` ASC) USING BTREE,
  INDEX `idx_audit_emp`(`tenant_id` ASC, `audit_emp_id` ASC) USING BTREE,
  INDEX `idx_audit_result`(`audit_result` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审批操作记录' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for audit_rule
-- ----------------------------
DROP TABLE IF EXISTS `audit_rule`;
CREATE TABLE `audit_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `rule_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则名称',
  `min_amount` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '最小金额',
  `max_amount` decimal(12, 2) NULL DEFAULT NULL COMMENT '最大金额（NULL表示不限）',
  `need_dept_audit` tinyint NULL DEFAULT 1 COMMENT '是否需要部门审批 0否 1是',
  `need_finance_audit` tinyint NULL DEFAULT 1 COMMENT '是否需要财务审批 0否 1是',
  `need_manager_audit` tinyint NULL DEFAULT 0 COMMENT '是否需要总经理审批 0否 1是',
  `free_audit_threshold` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '免审金额阈值（低于此金额免审）',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_tenant`(`tenant_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审批规则配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for budget_error_record
-- ----------------------------
DROP TABLE IF EXISTS `budget_error_record`;
CREATE TABLE `budget_error_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `dept_id` bigint NOT NULL COMMENT '部门ID',
  `check_month` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对账月份 yyyy-MM',
  `cache_used` decimal(12, 2) NOT NULL COMMENT 'Redis缓存占用金额',
  `db_used` decimal(12, 2) NOT NULL COMMENT '数据库占用金额',
  `diff_amount` decimal(12, 2) NOT NULL COMMENT '差额',
  `handle_status` tinyint NULL DEFAULT 0 COMMENT '0未处理 1已修正',
  `handle_emp_id` bigint NULL DEFAULT NULL COMMENT '处理人员工ID',
  `handle_time` datetime NULL DEFAULT NULL COMMENT '处理时间',
  `handle_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '处理备注',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_tenant_month`(`tenant_id` ASC, `check_month` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '预算对账差错单据' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for dept_budget
-- ----------------------------
DROP TABLE IF EXISTS `dept_budget`;
CREATE TABLE `dept_budget`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `dept_id` bigint NOT NULL COMMENT '部门ID',
  `budget_month` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '预算月份 yyyy-MM',
  `total_amount` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '月度总预算',
  `used_amount` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '已占用预算',
  `surplus_amount` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '剩余预算',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_tenant_dept_month`(`tenant_id` ASC, `dept_id` ASC, `budget_month` ASC) USING BTREE,
  INDEX `idx_month`(`budget_month` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '部门月度预算表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for expense_bill
-- ----------------------------
DROP TABLE IF EXISTS `expense_bill`;
CREATE TABLE `expense_bill`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `bill_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '单据唯一编号',
  `msg_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'MQ消息幂等ID',
  `lock_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分布式锁标识',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '审批过期截止时间',
  `travel_id` bigint NULL DEFAULT NULL COMMENT '关联出差单ID',
  `emp_id` bigint NOT NULL COMMENT '提交人员工ID',
  `dept_id` bigint NOT NULL COMMENT '所属部门ID',
  `total_amount` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '报销总金额',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0待提交 1一级审批中 2二级审批中 3待付款 4已驳回 5已作废 6已付款',
  `close_month` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '报销所属月份（分表分片键）',
  `remark` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注说明',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_bill_no`(`tenant_id` ASC, `bill_no` ASC) USING BTREE,
  INDEX `idx_emp`(`tenant_id` ASC, `emp_id` ASC) USING BTREE,
  INDEX `idx_month`(`tenant_id` ASC, `close_month` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '报销单主表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for expense_item
-- ----------------------------
DROP TABLE IF EXISTS `expense_item`;
CREATE TABLE `expense_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `bill_id` bigint NOT NULL COMMENT '归属报销单ID',
  `cost_type` tinyint NOT NULL COMMENT '1交通 2住宿 3餐饮 4补贴 5招待',
  `amount` decimal(12, 2) NOT NULL COMMENT '单项金额',
  `travel_date` date NULL DEFAULT NULL COMMENT '费用发生日期',
  `invoice_id` bigint NULL DEFAULT NULL COMMENT '关联发票ID',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_bill`(`tenant_id` ASC, `bill_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '报销费用明细表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for finance_payment
-- ----------------------------
DROP TABLE IF EXISTS `finance_payment`;
CREATE TABLE `finance_payment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `bill_id` bigint NOT NULL COMMENT '报销单ID',
  `payment_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '付款流水号',
  `pay_amount` decimal(12, 2) NOT NULL COMMENT '实付金额',
  `pay_status` tinyint NOT NULL DEFAULT 0 COMMENT '0待付款 1付款成功 2付款失败 3处理中',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '付款时间',
  `pay_method` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '付款方式：银行转账/支付宝/微信等',
  `fail_reason` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `finance_emp_id` bigint NULL DEFAULT NULL COMMENT '操作财务员工ID',
  `card_id` bigint NULL DEFAULT NULL COMMENT '付款使用的企业银行卡ID',
  `bank_serial_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银行流水号（银行返回）',
  `callback_time` datetime NULL DEFAULT NULL COMMENT '银行异步回调时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_pay_no`(`tenant_id` ASC, `payment_no` ASC) USING BTREE,
  INDEX `idx_bill`(`tenant_id` ASC, `bill_id` ASC) USING BTREE,
  INDEX `idx_card`(`tenant_id` ASC, `card_id` ASC) USING BTREE,
  INDEX `idx_status`(`tenant_id` ASC, `pay_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '财务付款台账' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for invoice_info
-- ----------------------------
DROP TABLE IF EXISTS `invoice_info`;
CREATE TABLE `invoice_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `bill_id` bigint NULL DEFAULT NULL COMMENT '归属报销单ID',
  `emp_id` bigint NULL DEFAULT NULL COMMENT '上传人员工ID',
  `invoice_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发票代码',
  `invoice_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发票号码',
  `invoice_date` date NULL DEFAULT NULL COMMENT '开票日期',
  `total_price` decimal(12, 2) NOT NULL COMMENT '发票总金额',
  `file_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'MinIO加密文件地址',
  `is_paid` tinyint NULL DEFAULT 0 COMMENT '0未归档 1已付款归档',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_invoice_key`(`tenant_id` ASC, `invoice_code` ASC, `invoice_no` ASC) USING BTREE,
  INDEX `idx_bill`(`tenant_id` ASC, `bill_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 16 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '电子发票信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for local_msg
-- ----------------------------
DROP TABLE IF EXISTS `local_msg`;
CREATE TABLE `local_msg`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NULL DEFAULT NULL COMMENT '租户ID',
  `msg_topic` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '消息主题',
  `msg_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '消息唯一幂等键',
  `msg_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '消息JSON内容',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0待发送 1已发送 2消费成功 3消费失败',
  `retry_count` int NULL DEFAULT 0 COMMENT '重试次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_msg_key`(`msg_key` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '本地消息事务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for platform_tenant
-- ----------------------------
DROP TABLE IF EXISTS `platform_tenant`;
CREATE TABLE `platform_tenant`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '租户主键',
  `tenant_id` bigint NOT NULL COMMENT '租户唯一ID',
  `company_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '企业名称',
  `credit_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '统一社会信用代码',
  `contact_name` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '企业联系人',
  `contact_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '联系电话',
  `admin_username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '管理员用户名',
  `admin_password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '管理员密码（加密）',
  `close_day` tinyint NOT NULL DEFAULT 30 COMMENT '月度报销截止日',
  `audit_day` tinyint NOT NULL DEFAULT 7 COMMENT '审批有效天数',
  `limit_qps` int NOT NULL DEFAULT 200 COMMENT '接口限流阈值',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '0冻结 1正常',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除：0未删，1已删',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_tenant_id`(`tenant_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '平台租户' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_department
-- ----------------------------
DROP TABLE IF EXISTS `sys_department`;
CREATE TABLE `sys_department`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父部门ID',
  `dept_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部门名称',
  `sort` int NULL DEFAULT 0 COMMENT '排序号',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：0停用，1正常',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_tenant`(`tenant_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '部门表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_employee
-- ----------------------------
DROP TABLE IF EXISTS `sys_employee`;
CREATE TABLE `sys_employee`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `dept_id` bigint NOT NULL COMMENT '所属部门ID',
  `emp_name` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '员工姓名',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录手机号',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '加密密码',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `role_key` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色标识',
  `avatar` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像URL',
  `bank_card_no` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银行卡号',
  `bank_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '开户银行',
  `status` tinyint NULL DEFAULT 1 COMMENT '0离职 1在职',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_phone`(`tenant_id` ASC, `phone` ASC) USING BTREE,
  INDEX `idx_dept`(`tenant_id` ASC, `dept_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '员工表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_notification
-- ----------------------------
DROP TABLE IF EXISTS `sys_notification`;
CREATE TABLE `sys_notification`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `target_emp_id` bigint NOT NULL COMMENT '接收人',
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'NOTICE/REMIND/NOTIFY',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `biz_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关联业务类型',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '关联业务ID',
  `is_read` tinyint NULL DEFAULT 0,
  `is_deleted` tinyint NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_target`(`tenant_id` ASC, `target_emp_id` ASC, `is_read` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统通知表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_permission
-- ----------------------------
DROP TABLE IF EXISTS `sys_permission`;
CREATE TABLE `sys_permission`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父权限ID',
  `perm_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '权限名称',
  `perm_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '接口权限标识',
  `path` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '路由路径',
  `icon` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图标',
  `type` tinyint NULL DEFAULT NULL COMMENT '1菜单 2按钮',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 144 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '权限菜单表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_role
-- ----------------------------
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID（平台角色为0）',
  `role_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色名称',
  `role_key` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色标识',
  `description` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色描述',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_role_key`(`tenant_id` ASC, `role_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_role_perm
-- ----------------------------
DROP TABLE IF EXISTS `sys_role_perm`;
CREATE TABLE `sys_role_perm`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `perm_id` bigint NOT NULL COMMENT '权限ID',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_rp`(`tenant_id` ASC, `role_id` ASC, `perm_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 118 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色权限关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for travel_apply
-- ----------------------------
DROP TABLE IF EXISTS `travel_apply`;
CREATE TABLE `travel_apply`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` bigint NOT NULL COMMENT '租户ID',
  `emp_id` bigint NOT NULL COMMENT '申请人员工ID',
  `dept_id` bigint NOT NULL COMMENT '所属部门ID',
  `travel_start` date NOT NULL COMMENT '出差开始日期',
  `travel_end` date NOT NULL COMMENT '出差结束日期',
  `travel_addr` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '出差地点',
  `travel_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '出差事由',
  `estimate_amount` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '预估费用',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0草稿 1审批中 2已通过 3驳回',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '是否逻辑删除',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_emp`(`tenant_id` ASC, `emp_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '出差申请表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for month_closing
-- 来源：month_closing_ddl.sql（字段与 MonthClosing.java 实体对齐）
-- ----------------------------
DROP TABLE IF EXISTS `month_closing`;
CREATE TABLE `month_closing` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `tenant_id`       BIGINT       NOT NULL COMMENT '租户ID',
    `close_month`     VARCHAR(7)   NOT NULL COMMENT '关账月份，格式 YYYY-MM',
    `is_closed`       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已关账：0=未关账，1=已关账',
    `closed_by`       BIGINT       NULL COMMENT '关账人ID',
    `closed_at`       DATETIME     NULL COMMENT '关账时间',
    `closed_remark`   VARCHAR(500) NULL COMMENT '关账说明',
    `reopen_by`       BIGINT       NULL COMMENT '解账人ID',
    `reopened_at`     DATETIME     NULL COMMENT '解账时间',
    `reopen_remark`   VARCHAR(500) NULL COMMENT '解账原因',
    `version`         INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `is_deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
    `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tenant_month` (`tenant_id`, `close_month`),
    KEY `idx_is_closed` (`is_closed`),
    KEY `idx_close_month` (`close_month`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '月度关账记录表';

-- ----------------------------
-- Table structure for finance_config
-- 来源：month_closing_ddl.sql（字段与 FinanceConfig.java 实体对齐）
-- ----------------------------
DROP TABLE IF EXISTS `finance_config`;
CREATE TABLE `finance_config` (
    `id`                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `tenant_id`         BIGINT      NOT NULL COMMENT '租户ID',
    `close_day`         INT         NOT NULL DEFAULT 28 COMMENT '每月关账日（1-31），默认28号',
    `allow_reopen`      TINYINT     NOT NULL DEFAULT 0 COMMENT '是否允许解账：0=否，1=是',
    `allow_reopen_days` INT         NOT NULL DEFAULT 5 COMMENT '关账后允许解账的天数',
    `allow_post_submit` TINYINT     NOT NULL DEFAULT 0 COMMENT '关账后是否允许提交新单据：0=否，1=是',
    `updated_by`        BIGINT      NULL COMMENT '最后修改人ID',
    `updated_at`        DATETIME    NULL COMMENT '最后修改时间',
    `is_deleted`        TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
    `create_time`       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tenant_id` (`tenant_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '财务关账规则配置表';

-- ----------------------------
-- Table structure for finance_company_bank_card
-- 来源：reconciliation_ddl.sql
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
-- 来源：reconciliation_ddl.sql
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
  `emp_id` bigint NULL DEFAULT NULL COMMENT '员工ID（用于员工收支汇总）',
  `emp_card_no_snapshot` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '员工银行卡号（脱敏后）',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `happened_time` datetime NOT NULL COMMENT '业务实际发生时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_card`(`tenant_id` ASC, `card_id` ASC, `happened_time` ASC) USING BTREE,
  INDEX `idx_emp`(`tenant_id` ASC, `emp_id` ASC, `happened_time` ASC) USING BTREE,
  INDEX `idx_biz`(`tenant_id` ASC, `biz_type` ASC, `biz_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_payment_ledger`(`tenant_id` ASC, `biz_type` ASC, `biz_id` ASC, `direction` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '银行流水台账' ROW_FORMAT = DYNAMIC;

-- ============================================================
-- 二、种子数据（INSERT 语句）
-- 来源：travel_reimburse_data.sql + reconciliation_ddl.sql 末尾的企业卡示例
-- ============================================================

-- ----------------------------
-- Records of audit_record
-- ----------------------------
INSERT INTO `audit_record` VALUES (4, 1, NULL, 6, 2, 'TRV-6', '????A', NULL, 1000.00, '海南师范大学', NULL, NULL, 1, NULL, NULL, NULL, 0, '2026-06-26 11:30:41', '2026-06-26 11:30:41', 3);
INSERT INTO `audit_record` VALUES (5, 1, NULL, 7, 2, 'TRV-7', '????A', NULL, 2000.00, '海南大学', 2, '部门经理A', 1, NULL, NULL, NULL, 0, '2026-06-26 15:50:41', '2026-06-26 16:00:00', 1);
INSERT INTO `audit_record` VALUES (6, 1, NULL, 8, 2, 'TRV-8', '????A', NULL, 10000.00, '郑州大学', 2, '部门经理A', 1, NULL, NULL, NULL, 0, '2026-06-26 15:55:59', '2026-06-26 16:00:00', 1);
INSERT INTO `audit_record` VALUES (7, 1, NULL, 9, 2, 'TRV-9', '????A', NULL, 100.00, 'A', NULL, NULL, 1, NULL, NULL, NULL, 0, '2026-06-26 16:14:55', '2026-06-26 16:14:55', 1);

-- ----------------------------
-- Records of audit_rule
-- ----------------------------
INSERT INTO `audit_rule` VALUES (1, 1, '小额免审规则', 0.00, 500.00, 1, 0, 0, 500.00, 1, 1, '2026-06-23 23:28:00', '2026-06-24 01:04:03');
INSERT INTO `audit_rule` VALUES (2, 1, '标准审批流程', 500.01, 5002.00, 1, 1, 1, 0.00, 1, 0, '2026-06-23 23:28:00', '2026-06-25 16:32:06');
INSERT INTO `audit_rule` VALUES (3, 1, '大额审批流程', 5000.01, 0.00, 1, 1, 0, 0.00, 1, 1, '2026-06-23 23:28:00', '2026-06-24 01:02:08');
INSERT INTO `audit_rule` VALUES (4, 1, '大额', 0.00, 0.00, 1, 1, 0, 0.00, 1, NULL, NULL, NULL);
INSERT INTO `audit_rule` VALUES (5, 1, '是否', 0.00, 1.00, 1, 1, 0, 0.00, 1, NULL, NULL, NULL);
INSERT INTO `audit_rule` VALUES (6, 1, '普通规则报销', 0.00, 5000.00, 1, 1, 0, 0.00, 1, NULL, NULL, NULL);

-- ----------------------------
-- Records of dept_budget
-- ----------------------------
INSERT INTO `dept_budget` VALUES (1, 1, 1, '2026-06', 60000.00, 0.00, 60000.00, 0, '2026-06-23 23:28:00', '2026-06-25 00:37:36');
INSERT INTO `dept_budget` VALUES (2, 1, 2, '2026-06', 40000.00, 0.00, 40000.00, 0, '2026-06-23 23:28:00', '2026-06-25 00:37:41');
INSERT INTO `dept_budget` VALUES (3, 1, 3, '2026-06', 30000.00, 0.00, 30000.00, 0, '2026-06-23 23:28:00', '2026-06-25 00:37:44');

-- ----------------------------
-- Records of platform_tenant
-- ----------------------------
INSERT INTO `platform_tenant` VALUES (1, 1, '测试科技有限公司', '91110000MA01ABCD12', '张三', '13800138008', 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 25, 7, 200, 1, 0, '2026-06-23 23:28:00', '2026-06-26 11:43:19');

-- ----------------------------
-- Records of sys_department
-- ----------------------------
INSERT INTO `sys_department` VALUES (1, 1, 0, '技术部', 1, 1, 0, '2026-06-23 23:28:00', '2026-06-24 23:41:27');
INSERT INTO `sys_department` VALUES (2, 1, 0, '销售部', 2, 1, 0, '2026-06-23 23:28:00', '2026-06-24 23:41:29');
INSERT INTO `sys_department` VALUES (3, 1, 1, '研发组', 1, 1, 1, '2026-06-23 23:28:00', '2026-06-26 12:49:45');
INSERT INTO `sys_department` VALUES (5, 1, 0, '开发部', 0, 1, 1, NULL, '2026-06-25 00:11:03');
INSERT INTO `sys_department` VALUES (6, 1, 0, '完全', 0, 1, 1, '2026-06-24 23:47:51', '2026-06-24 23:54:45');
INSERT INTO `sys_department` VALUES (7, 1, 0, '财务部', 0, 1, 0, '2026-06-26 11:59:04', '2026-06-26 11:59:04');

-- ----------------------------
-- Records of sys_employee
-- ----------------------------
INSERT INTO `sys_employee` VALUES (1, 1, 1, '管理员A', '13800138000', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 2, 'ENTERPRISE_ADMIN', NULL, NULL, NULL, 1, 0, '2026-06-23 23:28:00', '2026-06-25 00:40:09');
INSERT INTO `sys_employee` VALUES (2, 1, 1, '部门经理A', '13800138001', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 3, 'DEPT_MANAGER', NULL, NULL, NULL, 1, 0, '2026-06-23 23:28:00', '2026-06-25 00:40:12');
INSERT INTO `sys_employee` VALUES (3, 1, 1, '普通员工A', '13800138002', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 4, 'EMPLOYEE', NULL, '110101199001011234', '中国银行', 1, 0, '2026-06-23 23:28:00', '2026-06-25 00:40:15');
INSERT INTO `sys_employee` VALUES (4, 1, 7, '财务人员A', '13800138003', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 5, 'FINANCE', NULL, NULL, NULL, 1, 0, '2026-06-23 23:28:00', '2026-06-25 00:40:18');
INSERT INTO `sys_employee` VALUES (5, 0, 0, '平台管理员A', '13800000005', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 1, 'PLATFORM_ADMIN', NULL, NULL, NULL, 1, 0, '2026-06-23 23:28:00', '2026-06-25 00:40:21');
INSERT INTO `sys_employee` VALUES (6, 1, 2, '部门经理B', '13800000006', '$2a$10$88sSw9SYVOkD85VL5vpY5udgZr/ZlUl9SdDUyP3EWS295fNz8Kq32', 2, 'ENTERPRISE_ADMIN', NULL, NULL, NULL, 1, 0, '2026-06-25 16:33:06', '2026-06-25 16:33:06');
INSERT INTO `sys_employee` VALUES (7, 1, 7, '部门经理B', '13800000007', '$2a$10$MaUCHymvlE29kmppL6DfUegwdA9dg81XZKKk6JL7VJA.C/qT.NLz6', 3, 'DEPT_MANAGER', NULL, NULL, NULL, 1, 0, '2026-06-26 11:59:39', '2026-06-26 11:59:39');
INSERT INTO `sys_employee` VALUES (8, 1, 1, '普通员工B', '13800000008', '$2a$10$D8hmMAw0dccWAPeLE1toXOCJKMYDBznzIkNcTNr8U/qCekh/RoJXq', 4, 'EMPLOYEE', NULL, NULL, NULL, 1, 0, '2026-06-26 12:06:25', '2026-06-26 12:06:25');

-- ----------------------------
-- Records of sys_permission
-- ----------------------------
INSERT INTO `sys_permission` VALUES (1, 0, '首页', 'home', '/home', 'HomeFilled', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (2, 0, '系统管理', 'system', '/system', 'Setting', 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (3, 0, '企业管理', 'enterprise', '/enterprise', 'OfficeBuilding', 1, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (4, 0, '出差管理', 'travel', '/travel', 'Promotion', 1, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (5, 0, '报销管理', 'expense', '/expense', 'Document', 1, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (6, 0, '审批管理', 'audit', '/audit', 'Check', 1, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (7, 0, '财务管理', 'finance', '/finance', 'Money', 1, 6, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (8, 0, '系统设置', 'settings', '/settings', 'Tools', 1, 7, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (21, 2, '租户管理', 'tenant', '/system/tenant', 'OfficeBuilding', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (22, 2, '参数配置', 'parameter', '/system/parameter', 'Tools', 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (23, 2, '运维管控', 'operation', '/system/operation', 'Monitor', 1, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (31, 3, '部门管理', 'department', '/enterprise/department', 'Grid', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (32, 3, '预算管理', 'budget', '/enterprise/budget', 'Coin', 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (33, 3, '员工管理', 'employee', '/enterprise/employee', 'User', 1, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (34, 3, '审批规则', 'approvalRule', '/enterprise/approvalRule', 'SetUp', 1, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (41, 4, '出差申请', 'travelApply', '/travel/apply', 'Promotion', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (51, 5, '报销单管理', 'expenseBill', '/expense/bill', 'Document', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (52, 5, '发票管理', 'invoice', '/expense/invoice', 'Tickets', 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (61, 6, '我的审批', 'myAudit', '/audit/myAudit', 'Check', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (71, 7, '付款管理', 'payment', '/finance/payment', 'Wallet', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (72, 7, '对账管理', 'reconciliation', '/finance/reconciliation', 'TrendCharts', 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (73, 7, '报表导出', 'report', '/finance/report', 'DataLine', 1, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (81, 8, '权限菜单', 'permission', '/settings/permission', 'Key', 1, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (101, 21, '新增租户', 'tenant:add', NULL, NULL, 2, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (102, 21, '编辑租户', 'tenant:edit', NULL, NULL, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (103, 21, '启用租户', 'tenant:enable', NULL, NULL, 2, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (104, 21, '冻结租户', 'tenant:freeze', NULL, NULL, 2, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (105, 21, '删除租户', 'tenant:delete', NULL, NULL, 2, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (111, 31, '新增部门', 'department:add', NULL, NULL, 2, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (112, 31, '编辑部门', 'department:edit', NULL, NULL, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (113, 31, '删除部门', 'department:delete', NULL, NULL, 2, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (121, 33, '新增员工', 'employee:add', NULL, NULL, 2, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (122, 33, '编辑员工', 'employee:edit', NULL, NULL, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (123, 33, '删除员工', 'employee:delete', NULL, NULL, 2, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (124, 33, '重置密码', 'employee:resetPwd', NULL, NULL, 2, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (125, 33, '启用禁用', 'employee:toggle', NULL, NULL, 2, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (131, 32, '分配预算', 'budget:add', NULL, NULL, 2, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (132, 32, '调整预算', 'budget:edit', NULL, NULL, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (141, 34, '新增规则', 'approvalRule:add', NULL, NULL, 2, 0, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (142, 34, '编辑规则', 'approvalRule:edit', NULL, NULL, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_permission` VALUES (143, 34, '删除规则', 'approvalRule:delete', NULL, NULL, 2, 2, 0, '2026-06-23 23:28:00', NULL);

-- ----------------------------
-- Records of sys_role
-- ----------------------------
INSERT INTO `sys_role` VALUES (1, 0, '平台超级管理员', 'PLATFORM_ADMIN', '平台运营管理人员', 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role` VALUES (2, 0, '企业管理员', 'ENTERPRISE_ADMIN', '企业行政/人事管理人员', 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role` VALUES (3, 0, '部门主管', 'DEPT_MANAGER', '部门负责人', 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role` VALUES (4, 0, '普通员工', 'EMPLOYEE', '业务外勤人员', 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role` VALUES (5, 0, '企业财务', 'FINANCE', '企业出纳财务人员', 0, '2026-06-23 23:28:00', NULL);

-- ----------------------------
-- Records of sys_role_perm
-- ----------------------------
INSERT INTO `sys_role_perm` VALUES (1, 0, 1, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (2, 0, 1, 2, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (3, 0, 1, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (4, 0, 1, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (5, 0, 1, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (6, 0, 1, 6, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (7, 0, 1, 7, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (8, 0, 1, 8, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (9, 0, 1, 21, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (10, 0, 1, 22, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (11, 0, 1, 23, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (12, 0, 1, 31, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (13, 0, 1, 32, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (14, 0, 1, 33, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (15, 0, 1, 34, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (16, 0, 1, 41, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (17, 0, 1, 51, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (18, 0, 1, 52, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (19, 0, 1, 61, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (20, 0, 1, 71, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (21, 0, 1, 72, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (22, 0, 1, 73, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (23, 0, 1, 81, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (24, 0, 1, 101, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (25, 0, 1, 102, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (26, 0, 1, 103, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (27, 0, 1, 104, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (28, 0, 1, 105, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (29, 0, 1, 111, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (30, 0, 1, 112, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (31, 0, 1, 113, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (32, 0, 1, 121, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (33, 0, 1, 122, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (34, 0, 1, 123, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (35, 0, 1, 124, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (36, 0, 1, 125, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (37, 0, 1, 131, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (38, 0, 1, 132, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (39, 0, 1, 141, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (40, 0, 1, 142, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (41, 0, 1, 143, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (64, 0, 2, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (65, 0, 2, 3, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (66, 0, 2, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (67, 0, 2, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (68, 0, 2, 8, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (69, 0, 2, 31, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (70, 0, 2, 32, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (71, 0, 2, 33, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (72, 0, 2, 34, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (73, 0, 2, 41, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (74, 0, 2, 51, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (75, 0, 2, 52, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (76, 0, 2, 81, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (77, 0, 2, 111, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (78, 0, 2, 112, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (79, 0, 2, 113, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (80, 0, 2, 121, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (81, 0, 2, 122, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (82, 0, 2, 123, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (83, 0, 2, 124, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (84, 0, 2, 125, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (85, 0, 2, 131, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (86, 0, 2, 132, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (87, 0, 2, 141, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (88, 0, 2, 142, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (89, 0, 2, 143, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (90, 0, 3, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (91, 0, 3, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (92, 0, 3, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (93, 0, 3, 6, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (94, 0, 3, 41, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (95, 0, 3, 51, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (96, 0, 3, 52, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (97, 0, 3, 61, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (98, 0, 4, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (99, 0, 4, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (100, 0, 4, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (101, 0, 4, 41, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (102, 0, 4, 51, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (103, 0, 4, 52, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (104, 0, 5, 1, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (105, 0, 5, 4, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (106, 0, 5, 5, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (107, 0, 5, 7, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (108, 0, 5, 41, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (109, 0, 5, 51, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (110, 0, 5, 52, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (111, 0, 5, 71, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (112, 0, 5, 72, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (113, 0, 5, 73, 0, '2026-06-23 23:28:00', NULL);
INSERT INTO `sys_role_perm` VALUES (114, 0, 2, 6, 0, '2026-06-25 17:46:48', NULL);
INSERT INTO `sys_role_perm` VALUES (115, 0, 2, 61, 0, '2026-06-25 17:46:48', NULL);
INSERT INTO `sys_role_perm` VALUES (116, 0, 5, 6, 0, '2026-06-25 17:46:48', NULL);
INSERT INTO `sys_role_perm` VALUES (117, 0, 5, 61, 0, '2026-06-25 17:46:48', NULL);

-- ----------------------------
-- Records of travel_apply
-- ----------------------------
INSERT INTO `travel_apply` VALUES (6, 1, 3, 3, '2026-06-27', '2026-06-29', '海南师范大学', '上学', 1000.00, 1, 0, '2026-06-26 11:30:41', '2026-06-26 11:30:41');
INSERT INTO `travel_apply` VALUES (7, 1, 3, 1, '2026-06-27', '2026-06-30', '海南大学', '研究生', 2000.00, 1, 0, '2026-06-26 15:50:40', '2026-06-26 15:50:40');
INSERT INTO `travel_apply` VALUES (8, 1, 3, 1, '2026-06-27', '2026-06-30', '郑州大学', '吃饭', 10000.00, 1, 0, '2026-06-26 15:55:58', '2026-06-26 15:55:58');
INSERT INTO `travel_apply` VALUES (9, 1, 3, 1, '2026-06-27', '2026-06-30', 'A', '啊', 100.00, 1, 0, '2026-06-26 16:14:55', '2026-06-26 16:14:55');

-- ----------------------------
-- Records of finance_company_bank_card（示例企业卡，便于初次体验，可删除）
-- 来源：reconciliation_ddl.sql 末尾种子数据
-- ----------------------------
INSERT INTO `finance_company_bank_card` (`tenant_id`, `card_no`, `card_name`, `bank_name`, `account_holder`, `balance`, `status`, `remark`) VALUES
(1, '6222021234567890123', '基本户-工商银行XXX支行', '工商银行', '云途科技有限公司', 500000.00, 1, '对公基本户'),
(1, '6228480000000000001', '结算户-农业银行', '农业银行', '云途科技有限公司', 200000.00, 1, '日常报销付款');

SET FOREIGN_KEY_CHECKS = 1;
