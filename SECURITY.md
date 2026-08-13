# 安全加固变更记录（第三阶段）

> 本文档仅记录第三阶段对 Controller 层 RBAC 的补充加固。
> 第一、二阶段的全量审计报告请见 [`安全审计报告与修复计划.md`](./安全审计报告与修复计划.md)。

---

## 1. 背景

第一阶段已完成"财务/运维/管理员"接口的角色校验（`RoleGuard.requireXxx()`），第二阶段已完成租户隔离 + 横向越权防护。第三阶段的目标是：

- 补齐出差/报销/发票/审批/部门/员工/角色/预算/菜单/仪表盘等**剩余 Controller** 的入口角色校验；
- 在 `RoleGuard` 中引入更通用的复合角色校验方法，简化后续维护。

## 2. 改动一览

### 2.1 新增 `RoleGuard` 通用方法

文件：`common/src/main/java/com/yuntu/common/security/RoleGuard.java`

```java
// 业务侧角色：员工/主管/财务（可发起出差或报销）
public static void requireBusinessRole()
// 业务侧角色 + 管理员（财务不需要的场景）
public static void requireBusinessOrAdmin()
// 审批角色：主管审批 + 财务审批 + 管理员
public static void requireAuditRole()
```

### 2.2 补齐的 Controller

| Controller | 改动 | 校验方法 |
|---|---|---|
| `TravelApplyController` | 全部 7 个入口方法 | `requireBusinessOrAdmin()` |
| `ExpenseBillController` | 全部 9 个入口方法 | `requireBusinessOrAdmin()` |
| `InvoiceController` | 4 个数据入口方法（preview 不加，资源预览走 JWT 网关） | `requireBusinessOrAdmin()` |
| `AuditController` | 全部 5 个入口方法 | `requireAuditRole()` |
| `AuditRuleController.list` | 列表查询 | `requireEnterpriseOrPlatformAdmin()` |
| `DepartmentController` | 全部 5 个入口方法 | `requireEnterpriseOrPlatformAdmin()` |
| `RoleController` | 全部 6 个入口方法 | `requireEnterpriseOrPlatformAdmin()` |
| `EmployeeController` | 全部 8 个入口方法 | `requireEnterpriseOrPlatformAdmin()` |
| `BudgetController.list` | 列表 | `requireAdminOrFinance()` |
| `BudgetController.usage` | 用量查询（业务侧也允许查本部门） | `requireBusinessOrAdmin()` |
| `BudgetController.save` | 创建/修改预算 | `requireEnterpriseOrPlatformAdmin()` |
| `MenuController.tree` | 权限菜单树 | `requireEnterpriseOrPlatformAdmin()` |
| `MenuController.permission.*` | 权限 CRUD | `requirePlatformAdmin()` |
| `finance.DashboardController` | 财务仪表盘 | `requireFinance()` |
| `tenant.DashboardController.enterpriseAdmin` | 企业仪表盘 | `requireEnterpriseOrPlatformAdmin()` |
| `tenant.DashboardController.platformAdmin` | 平台仪表盘 | `requirePlatformAdmin()` |
| `audit.DashboardController.deptManager` | 主管仪表盘 | `requireDeptManager()` |
| `expense.DashboardController.employee` | 员工仪表盘 | `requireBusinessOrAdmin()` |

### 2.3 故意不加校验的接口

| 接口 | 原因 |
|---|---|
| `InvoiceController.preview/{*path}` | 资源预览由 Vue 在 `<img src>` 中直接调用，依赖 Gateway JWT 保护 |
| `FinancePaymentController.internal/create-pending` | 内部 Feign 接口（透传 EMPLOYEE token），需要部署层（Gateway 白名单 / 服务间 mTLS / 独立 service token）补齐，见下文 §3 |

## 3. 仍需在生产环境补齐的安全改进

详见 [`安全审计报告与修复计划.md`](./安全审计报告与修复计划.md) 第五节"待第三阶段"。其中本阶段新增的注意点：

- **内部接口 `/payment/internal/create-pending`**：当前未做角色校验，存在被外部攻击者利用 EMPLOYEE token 伪造免审报销单预创建付款记录的风险。生产环境必须通过部署层（Spring Cloud Gateway 路由白名单 / mTLS / 服务间独立 Token）限制为内网可达。
