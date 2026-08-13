/*
 Navicat Premium Dump SQL

 Source Server         : test
 Source Server Type    : MySQL
 Source Server Version : 80043 (8.0.43)
 Source Host           : localhost:3306
 Source Schema         : travel_reimburse

 Target Server Type    : MySQL
 Target Server Version : 80043 (8.0.43)
 File Encoding         : 65001

 Date: 30/06/2026 00:25:51
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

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

SET FOREIGN_KEY_CHECKS = 1;

-- ----------------------------
-- ALTER: 增加 finance_payment.pay_method 字段
-- ----------------------------
ALTER TABLE `finance_payment`
  ADD COLUMN `pay_method` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL
  COMMENT '付款方式：银行转账/支付宝/微信等' AFTER `pay_time`;

-- ----------------------------
-- ALTER: 增加 finance_payment 银企直连相关字段（幂等）
-- ----------------------------
-- 使用 INFORMATION_SCHEMA 判断字段是否存在，避免重复 ALTER 报错
DROP PROCEDURE IF EXISTS add_finance_payment_columns;
DELIMITER //
CREATE PROCEDURE add_finance_payment_columns()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'finance_payment'
                   AND COLUMN_NAME = 'card_id') THEN
    ALTER TABLE `finance_payment`
      ADD COLUMN `card_id` bigint NULL DEFAULT NULL
        COMMENT '付款使用的企业银行卡ID' AFTER `finance_emp_id`,
      ADD INDEX `idx_card`(`tenant_id` ASC, `card_id` ASC);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'finance_payment'
                   AND COLUMN_NAME = 'bank_serial_no') THEN
    ALTER TABLE `finance_payment`
      ADD COLUMN `bank_serial_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL
        COMMENT '银行流水号（银行返回）' AFTER `card_id`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'finance_payment'
                   AND COLUMN_NAME = 'callback_time') THEN
    ALTER TABLE `finance_payment`
      ADD COLUMN `callback_time` datetime NULL DEFAULT NULL
        COMMENT '银行异步回调时间' AFTER `bank_serial_no`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = 'finance_payment'
                   AND INDEX_NAME = 'idx_status') THEN
    ALTER TABLE `finance_payment`
      ADD INDEX `idx_status`(`tenant_id` ASC, `pay_status` ASC);
  END IF;
END//
DELIMITER ;
CALL add_finance_payment_columns();
DROP PROCEDURE add_finance_payment_columns;
