import { createRouter, createWebHistory } from 'vue-router'
import Layout from '@/components/Layout.vue'
import { useUserStore } from '@/store/user'

export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', requiresAuth: false }
  }
]

export const asyncRoutes = [
  {
    path: '/',
    component: Layout,
    redirect: '/home',
    meta: { title: '首页', icon: 'HomeFilled', requiresAuth: true, singleMenu: true },
    children: [
      {
        path: '/home',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled', requiresAuth: true }
      }
    ]
  },
  {
    path: '/system',
    component: Layout,
    redirect: '/system/tenant',
    meta: { title: '系统管理', icon: 'Setting', roles: ['PLATFORM_ADMIN'] },
    children: [
      {
        path: '/system/tenant',
        name: 'TenantManage',
        component: () => import('@/views/system/tenant/index.vue'),
        meta: { title: '租户管理', roles: ['PLATFORM_ADMIN'] }
      },
      {
        path: '/system/parameter',
        name: 'ParameterConfig',
        component: () => import('@/views/system/parameter/index.vue'),
        meta: { title: '参数配置', roles: ['PLATFORM_ADMIN'] }
      },
      {
        path: '/system/operation',
        name: 'OperationManage',
        component: () => import('@/views/system/operation/index.vue'),
        meta: { title: '运维管控', roles: ['PLATFORM_ADMIN'] }
      }
    ]
  },
  {
    path: '/enterprise',
    component: Layout,
    redirect: '/enterprise/department',
    meta: { title: '企业管理', icon: 'OfficeBuilding', roles: ['ENTERPRISE_ADMIN'] },
    children: [
      {
        path: '/enterprise/department',
        name: 'DepartmentManage',
        component: () => import('@/views/enterprise/department/index.vue'),
        meta: { title: '部门管理', roles: ['ENTERPRISE_ADMIN'] }
      },
      {
        path: '/enterprise/budget',
        name: 'BudgetManage',
        component: () => import('@/views/enterprise/budget/index.vue'),
        meta: { title: '预算管理', roles: ['ENTERPRISE_ADMIN'] }
      },
      {
        path: '/enterprise/employee',
        name: 'EmployeeManage',
        component: () => import('@/views/enterprise/employee/index.vue'),
        meta: { title: '员工管理', roles: ['ENTERPRISE_ADMIN'] }
      },
      {
        path: '/enterprise/approvalRule',
        name: 'ApprovalRule',
        component: () => import('@/views/enterprise/approvalRule/index.vue'),
        meta: { title: '审批规则', roles: ['ENTERPRISE_ADMIN'] }
      }
    ]
  },
  {
    path: '/enterprise-view',
    component: Layout,
    redirect: '/enterprise-view/travel',
    meta: { title: '业务总览', icon: 'DataBoard', roles: ['ENTERPRISE_ADMIN'] },
    children: [
      {
        path: '/enterprise-view/travel',
        name: 'EnterpriseTravel',
        component: () => import('@/views/enterprise/travel/index.vue'),
        meta: { title: '出差申请', roles: ['ENTERPRISE_ADMIN'] }
      },
      {
        path: '/enterprise-view/travel-detail',
        name: 'EnterpriseTravelDetail',
        component: () => import('@/views/enterprise/travel/detail.vue'),
        meta: { title: '出差申请详情', roles: ['ENTERPRISE_ADMIN'], hidden: true }
      },
      {
        path: '/enterprise-view/expense',
        name: 'EnterpriseExpense',
        component: () => import('@/views/enterprise/expense/index.vue'),
        meta: { title: '报销单', roles: ['ENTERPRISE_ADMIN'] }
      },
      {
        path: '/enterprise-view/expense-detail',
        name: 'EnterpriseExpenseDetail',
        component: () => import('@/views/enterprise/expense/detail.vue'),
        meta: { title: '报销单详情', roles: ['ENTERPRISE_ADMIN'], hidden: true }
      },
      {
        path: '/enterprise-view/payment',
        name: 'EnterprisePayment',
        component: () => import('@/views/enterprise/payment/index.vue'),
        meta: { title: '付款记录', roles: ['ENTERPRISE_ADMIN'] }
      }
    ]
  },
  {
    path: '/dept',
    component: Layout,
    redirect: '/dept/employee',
    meta: { title: '部门管理', icon: 'User', roles: ['DEPT_MANAGER'] },
    children: [
      {
        path: '/dept/employee',
        name: 'DeptEmployee',
        component: () => import('@/views/dept/employee/index.vue'),
        meta: { title: '员工管理', roles: ['DEPT_MANAGER'] }
      }
    ]
  },
  {
    path: '/travel',
    component: Layout,
    redirect: '/travel/apply',
    meta: { title: '差旅申请', icon: 'Briefcase', roles: ['EMPLOYEE', 'DEPT_MANAGER', 'FINANCE'] },
    children: [
      {
        path: '/travel/apply',
        name: 'TravelApply',
        component: () => import('@/views/travel/apply/index.vue'),
        meta: { title: '出差申请', roles: ['EMPLOYEE', 'DEPT_MANAGER', 'FINANCE'] }
      },
      {
        path: '/expense/bill',
        name: 'ExpenseBill',
        component: () => import('@/views/expense/bill/index.vue'),
        meta: { title: '报销申请', roles: ['EMPLOYEE', 'DEPT_MANAGER', 'FINANCE'] }
      }
    ]
  },
  {
    path: '/my-income',
    component: Layout,
    redirect: '/my-income/list',
    meta: { title: '我的收入', icon: 'Wallet', roles: ['EMPLOYEE'] },
    children: [
      {
        path: '/my-income/list',
        name: 'MyIncome',
        component: () => import('@/views/employee/income/index.vue'),
        meta: { title: '我的收入', roles: ['EMPLOYEE'] }
      }
    ]
  },
  {
    path: '/audit',
    component: Layout,
    redirect: '/audit/travel',
    meta: { title: '审批管理', icon: 'Check', roles: ['DEPT_MANAGER', 'FINANCE'] },
    children: [
      {
        path: '/audit/travel',
        name: 'TravelAudit',
        component: () => import('@/views/audit/myAudit/index.vue'),
        meta: { title: '出差审批', roles: ['DEPT_MANAGER'], bizType: 2 }
      },
      {
        path: '/audit/expense',
        name: 'ExpenseAudit',
        component: () => import('@/views/audit/myAudit/index.vue'),
        meta: { title: '报销审批', roles: ['DEPT_MANAGER', 'FINANCE'], bizType: 1 }
      }
    ]
  },
  {
    path: '/finance',
    component: Layout,
    redirect: '/finance/payment',
    meta: { title: '财务管理', icon: 'Money', roles: ['FINANCE'] },
    children: [
      {
        path: '/finance/payment',
        name: 'PaymentManage',
        component: () => import('@/views/finance/payment/index.vue'),
        meta: { title: '付款管理', roles: ['FINANCE'] }
      },
      {
        path: '/finance/ledger',
        name: 'BankLedger',
        component: () => import('@/views/finance/ledger/index.vue'),
        meta: { title: '流水台账', roles: ['FINANCE'] }
      },
      {
        path: '/finance/bank-card',
        name: 'BankCardManage',
        component: () => import('@/views/finance/bank-card/index.vue'),
        meta: { title: '账户管理', roles: ['FINANCE'] }
      },
      {
        path: '/finance/report',
        name: 'ReportExport',
        component: () => import('@/views/finance/report/index.vue'),
        meta: { title: '报表导出', roles: ['FINANCE'] }
      },
      {
        path: '/finance/month-closing',
        name: 'MonthClosing',
        component: () => import('@/views/finance/monthClosing/index.vue'),
        meta: { title: '月度关账', roles: ['FINANCE', 'ENTERPRISE_ADMIN', 'PLATFORM_ADMIN'] }
      }
    ]
  },
  {
    path: '/statistics',
    component: Layout,
    redirect: '/statistics/overview',
    meta: { title: '统计管理', icon: 'DataAnalysis', roles: ['FINANCE'] },
    children: [
      {
        path: '/statistics/overview',
        name: 'StatisticsOverview',
        component: () => import('@/views/finance/statistics/overview/index.vue'),
        meta: { title: '付款概览', roles: ['FINANCE'] }
      },
      {
        path: '/statistics/dept-rank',
        name: 'StatisticsDeptRank',
        component: () => import('@/views/finance/statistics/deptRank/index.vue'),
        meta: { title: '部门排行', roles: ['FINANCE'] }
      },
      {
        path: '/statistics/person-rank',
        name: 'StatisticsPersonRank',
        component: () => import('@/views/finance/statistics/personRank/index.vue'),
        meta: { title: '人员排行', roles: ['FINANCE'] }
      },
      {
        path: '/statistics/expense-type',
        name: 'StatisticsType',
        component: () => import('@/views/finance/statistics/typeDistribution/index.vue'),
        meta: { title: '费用类型', roles: ['FINANCE'] }
      }
    ]
  },
  {
    path: '/settings',
    component: Layout,
    redirect: '/settings/permission',
    meta: { title: '系统设置', icon: 'Tools', roles: ['PLATFORM_ADMIN'] },
    children: [
      {
        path: '/settings/permission',
        name: 'PermissionManage',
        component: () => import('@/views/settings/permission/index.vue'),
        meta: { title: '权限菜单', roles: ['PLATFORM_ADMIN'] }
      }
    ]
  },
  {
    path: '/profile',
    component: Layout,
    meta: { title: '个人中心', requiresAuth: true, hidden: true },
    children: [
      {
        path: '',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心', requiresAuth: true, hidden: true }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes: [...constantRoutes, ...asyncRoutes]
})

router.beforeEach(async (to, from, next) => {
  // Use store getter to avoid module initialization order issues
  const userStore = useUserStore()
  const token = localStorage.getItem('token')

  if (to.meta.requiresAuth === false) {
    next()
  } else if (!token) {
    next('/login')
  } else {
    // After page refresh, Pinia store reinitializes (userInfo = null, roleKey = ''),
    // but localStorage still has a valid token. Wait for userInfo load before deciding.
    if (!userStore.userInfo) {
      await userStore.getUserInfo()
    }

    // Re-check token after getUserInfo — it may have been cleared on failure
    if (!localStorage.getItem('token')) {
      next('/login')
      return
    }

    const userRole = userStore.roleKey
    const allowedRoles = to.meta.roles

    if (!allowedRoles || allowedRoles.length === 0 || (userRole && allowedRoles.includes(userRole))) {
      next()
    } else {
      next('/home')
    }
  }
})

export default router
