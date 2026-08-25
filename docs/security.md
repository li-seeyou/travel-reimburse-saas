# 安全与多租户隔离

> 本文档覆盖权限校验三层防线（前端路由守卫 → 网关 JWT → 后端 RoleGuard）以及多租户数据隔离方案。任何一层被绕过，下一层依然拦截。

---

## 一、多租户与数据隔离

**业务问题**：SaaS 模式下，A 公司员工绝对不能看到 B 公司的报销单，且管理员不能通过伪造 `tenantId` 参数访问其他租户数据。

**技术难点**：
- 每个请求都要带租户上下文，但 Controller 不应该重复写"取 tenantId → 拼到 WHERE 条件"模板代码
- 前端可能伪造任何参数，包括 `tenantId`
- 横向越权（同一租户内，员工 A 改员工 B 的报销单）同样要拦截

**解决方案**：
1. **实体层**：`TenantEntity` 基类，所有业务表实体继承，自带 `tenant_id` 列
2. **网关透传**：JWT 解析出 `tenantId` 后写入请求头 `X-Tenant-Id`，下游服务**不重新解析 JWT**
3. **请求级 ThreadLocal**：`UserContextInterceptor`（common 模块）从请求头恢复 `LoginUserContext`，请求结束 `finally` 清理，防止 Tomcat 线程池复用串租户
4. **查询层**：所有 MyBatis-Plus Wrapper 强制 `.eq(tenantId, LoginUserContext.getTenantId())`
5. **后端 RoleGuard 校验**：`TenantSecurity.resolveTenantId(frontendTenantId)`——管理员传参时校验合法性，普通用户**强制覆盖**为上下文租户

**为什么这样设计**：
- 不信任前端 `tenantId` 是 SaaS 系统的安全底线——前端只是"建议"，后端用 ThreadLocal 上下文覆盖
- 网关统一鉴权后下游不重复解析 JWT，节省每请求一次签名计算
- ThreadLocal 在请求结束必须清理，否则 Tomcat 线程池复用会导致下个请求拿到上个人的租户 ID（这是踩过的坑）

**最终行为**：
- A 公司员工请求 `/expense/list?tenantId=99` → 后端实际查 `WHERE tenant_id = {A的tenantId}`，前端传的 99 被丢弃
- 员工 A 调 `/expense/update?empId=99`（试图改员工 B 的单据）→ 后端校验 `bill.empId != 当前用户` → 403

---

## 二、权限校验体系（三层防线）

系统采用 **前端路由守卫 → 网关 JWT → 后端 RoleGuard** 三层防线，任何一层被绕过，下一层依然拦截。

### 2.1 第一层：前端路由守卫（用户体验层）

**文件**：`travel-reimburse-ui/src/router/index.js`

```
router.beforeEach
  ├─ to.meta.requiresAuth === false → 直接放行（登录页）
  ├─ 无 token → 跳转 /login
  ├─ Pinia 无 userInfo（页面刷新后）→ await getUserInfo() 从后端拉取
  ├─ allowedRoles = to.meta.roles
  │   ├─ 无 roles 限制 → 放行
  │   ├─ userRole ∈ roles → 放行
  │   └─ 否则 → 重定向 /home（兜底页）
```

**路由 meta.roles 示例**：

```js
{ path: '/finance', meta: { roles: ['FINANCE'] }, children: [
  { path: '/finance/payment',  meta: { roles: ['FINANCE'] } },
  { path: '/finance/month-closing', meta: { roles: ['FINANCE', 'ENTERPRISE_ADMIN', 'PLATFORM_ADMIN'] } }
]}
{ path: '/system', meta: { roles: ['PLATFORM_ADMIN'] } }   // 租户管理/参数
{ path: '/audit/travel', meta: { roles: ['DEPT_MANAGER'], bizType: 2 } }  // 出差审批
{ path: '/audit/expense', meta: { roles: ['DEPT_MANAGER', 'FINANCE'], bizType: 1 } }
```

> 前端权限只是体验层——直接输 URL 会被守卫拦，改本地代码伪造则被后两层拦截。

### 2.2 第二层：网关 JWT 鉴权（入口防线）

**文件**：`gateway-service/.../filter/JwtAuthFilter.java`（order=-100）

```
请求到达网关
  ├─ 白名单路径（/user/login、/user/sendCode、/user/resetPassword、/actuator、/swagger 等）→ 放行
  ├─ 取 Authorization: Bearer {token}
  │   ├─ 缺失 → 401
  │   ├─ JwtUtil 解析失败/过期 → 401
  │   └─ 校验通过 → 解析 claims：
  │        emp(tid)/tenantId(tid)/roleKey(role)/empName/phone/deptId(did)
  │      将用户身份写入请求头透传下游：
  │        X-Emp-Id / X-Tenant-Id / X-Role-Key / X-Emp-Name / X-Token / X-Dept-Id
  ▼
下游服务永远信任网关透传的头
```

**JWT Payload**：`tid`(tenantId) / `tname`(租户名) / `emp`(empId) / `phone` / `role`(roleKey) / `rname`(角色名) / `did`(deptId)，有效期 12 小时。

### 2.3 第三层：后端 RoleGuard（最终防线）

**文件**：`common/.../security/RoleGuard.java`，全部基于 `LoginUserContext.getRoleKey()` 判断。

| 方法 | 允许角色 | 典型使用场景 |
|---|---|---|
| `requirePlatformAdmin()` | PLATFORM_ADMIN | 租户管理、权限菜单管理 |
| `requireEnterpriseAdmin()` | ENTERPRISE_ADMIN | 保存/删除审批规则 |
| `requireEnterpriseOrPlatformAdmin()` | 企业+平台管理员 | 菜单管理接口 |
| `requireBusinessOrAdmin()` | 业务角色 + 管理员 | `/role/all` 角色下拉 |
| `requireAuditRole()` | DEPT_MANAGER / FINANCE | 审批操作 |
| `requireFinanceOrEnterpriseAdmin()` | FINANCE / ENTERPRISE_ADMIN | 财务相关接口 |

**使用方式为手动调用**（而非 AOP 注解），例如 `RoleController`：

```java
@GetMapping("/all")
public Result<List<Role>> all() {
    RoleGuard.requireBusinessOrAdmin();   // 业务角色或管理员才可拉取角色列表
    return Result.ok(roleMapper.selectList(null));
}
```

---

## 三、租户隔离与防越权（TenantSecurity）

**多租户三层隔离**：

1. **实体层**：所有业务表继承 `TenantEntity`，自带 `tenant_id` 列
2. **查询层**：所有查询 Wrapper 强制 `eq(tenantId, ...)`，值来自 `LoginUserContext.getTenantId()`，**绝不信任前端传的 tenantId**
3. **校验层**：`TenantSecurity.resolveTenantId(frontendTenantId)`——管理员传参时校验合法性，普通用户强制覆盖为上下文租户；`validateRecordAccess(recordTenantId)`——查出的数据若不属于当前租户直接拒绝

---

## 四、JWT 密钥一致性

- `tenant-user-service` 负责签发 JWT，`gateway-service` 负责校验，两者必须使用**同一个密钥**。
- 开发环境通过 `JwtSecretInjector` 注入；生产环境必须通过环境变量 `JWT_SECRET` 配置（至少 32 字符）。
- 具体配置项见根目录 `.env.example`。
