# 云途智报 - 企业差旅报销SaaS管控平台前端

## 项目简介

本项目为多租户企业级差旅报销SaaS平台前端，基于Vue3 + Element Plus + Vite技术栈开发。

## 技术栈

- **框架**: Vue 3.4+
- **构建工具**: Vite 5
- **UI组件库**: Element Plus 2.6
- **状态管理**: Pinia 2.1
- **路由**: Vue Router 4
- **HTTP客户端**: Axios
- **图表**: ECharts 5
- **日期处理**: Day.js
- **样式预处理器**: Sass

## 项目结构

```
travel-reimburse-ui/
├── src/
│   ├── api/                 # API接口层
│   │   ├── user.js         # 用户相关接口
│   │   ├── tenant.js       # 租户相关接口
│   │   ├── enterprise.js   # 企业管理接口
│   │   ├── expense.js      # 报销相关接口
│   │   ├── audit.js       # 审批相关接口
│   │   ├── finance.js      # 财务相关接口
│   │   └── request.js      # Axios封装
│   ├── assets/             # 静态资源
│   ├── components/          # 公共组件
│   │   └── Layout.vue      # 布局组件
│   ├── router/              # 路由配置
│   │   └── index.js       # 路由守卫
│   ├── store/               # 状态管理
│   │   ├── index.js
│   │   └── user.js
│   ├── styles/              # 全局样式
│   │   ├── variables.scss  # 变量定义
│   │   └── index.scss     # 全局样式
│   ├── utils/               # 工具函数
│   │   └── index.js       # 通用工具
│   ├── views/               # 页面视图
│   │   ├── login/         # 登录页
│   │   ├── home/          # 首页
│   │   ├── system/        # 系统管理（平台管理员）
│   │   │   ├── tenant/   # 租户管理
│   │   │   ├── parameter/ # 参数配置
│   │   │   └── operation/ # 运维管控
│   │   ├── enterprise/    # 企业管理（企业管理员）
│   │   │   ├── department/# 部门管理
│   │   │   ├── budget/    # 预算管理
│   │   │   ├── employee/  # 员工管理
│   │   │   └── approvalRule/ # 审批规则
│   │   ├── travel/        # 出差管理
│   │   │   └── apply/     # 出差申请
│   │   ├── expense/       # 报销管理
│   │   │   ├── bill/      # 报销单管理
│   │   │   └── invoice/   # 发票管理
│   │   ├── audit/         # 审批管理（部门主管）
│   │   │   └── myAudit/   # 我的审批
│   │   ├── finance/       # 财务管理（财务）
│   │   │   ├── payment/   # 付款管理
│   │   │   ├── ledger/    # 流水台账（含员工/银行卡筛选）
│   │   │   ├── bank-card/ # 账户管理
│   │   │   └── report/    # 报表导出
│   │   └── settings/      # 系统设置
│   │       └── permission/ # 权限菜单
│   ├── App.vue
│   └── main.js
├── index.html
├── package.json
└── vite.config.js
```

## 功能模块

### 1. 登录认证
- 手机号+密码登录
- 手机号+验证码登录
- JWT Token认证

### 2. 首页仪表盘
- 欢迎信息
- 统计数据卡片
- 快捷操作入口
- 待办事项
- 系统公告

### 3. 系统管理（平台超级管理员）
- 租户企业管理：新增、启用、冻结、注销
- 全局参数配置：关账日、审批天数、限流QPS
- 运维管控：网关配置、MQ监控、定时任务、缓存管理

### 4. 企业管理（企业管理员）
- 部门管理：树形组织架构
- 预算管理：部门月度预算分配
- 员工管理：CRUD、角色分配、密码重置
- 审批规则：自定义金额分流审批规则

### 5. 出差管理（普通员工/部门主管）
- 出差申请：新增、编辑、提交、撤回
- 出差记录查看

### 6. 报销管理（普通员工/部门主管）
- 报销单：新建、编辑、提交、撤回、作废
- 发票管理：上传、预览、查重、删除

### 7. 审批管理（部门主管）
- 待审批列表
- 已审批列表
- 审批操作：同意、驳回、转交
- 批量审批

### 8. 财务管理（企业财务）
- 付款台账：付款、批量付款、重试、撤销
- 对账管理：差错查看、人工修正
- 报表导出：部门费用、发票台账、员工报销

### 9. 系统设置（平台管理员）
- 权限菜单管理：菜单/按钮权限配置

## 角色权限体系

| 角色 | 标识 | 功能 |
|------|------|------|
| 平台超级管理员 | PLATFORM_ADMIN | 全平台运维、租户管理 |
| 企业管理员 | ENTERPRISE_ADMIN | 企业内部管理 |
| 部门主管 | DEPT_MANAGER | 部门审批 |
| 普通员工 | EMPLOYEE | 出差、报销 |
| 企业财务 | FINANCE | 付款、对账 |

## 报销单状态流转

```
待提交(0) → 审批中(1) → 已通过(2) → 已付款(5)
    ↓            ↓
  已作废(4)   已驳回(3)
```

## 安装与运行

```bash
# 安装依赖
npm install

# 开发环境运行
npm run dev

# 生产环境构建
npm run build

# 预览构建结果
npm run preview
```

## 环境变量

创建 `.env` 文件：

```env
VITE_API_BASE_URL=/api
```

## API代理配置

Vite开发服务器代理配置：

- `/api/tenant-user-service` → 后端租户用户服务
- `/api/gateway-service` → 后端网关服务
- `/api/expense-core-service` → 后端报销核心服务
- `/api/audit-flow-service` → 后端审批流转服务
- `/api/finance-settle-service` → 后端财务结算服务

## 开发规范

1. **组件命名**: 使用PascalCase（如 `ExpenseBill.vue`）
2. **API接口**: 使用camelCase（如 `getExpenseBillList`）
3. **状态管理**: Pinia store按模块分离
4. **样式规范**: 使用SCSS，使用BEM命名或Element Plus规范
5. **注释规范**: 仅在必要时添加注释

## 注意事项

1. 所有接口调用通过 `src/api/request.js` 封装的Axios实例
2. 路由守卫自动验证Token和角色权限
3. 租户隔离通过请求头传递 `tenant-id`
4. 文件上传使用FormData格式
5. 导出功能使用Blob处理文件下载
