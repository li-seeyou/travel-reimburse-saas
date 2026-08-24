<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><UserFilled /></el-icon></div>
        <div>
          <div class="page-header__title">{{ deptName }} · 员工管理</div>
          <div class="page-header__desc">管理部门员工信息、角色、银行卡与在职状态</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>新增员工</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="关键字">
          <el-input v-model="searchForm.keyword" placeholder="姓名 / 手机号" clearable style="width: 220px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="请选择" clearable style="width: 140px">
            <el-option label="在职" :value="1" />
            <el-option label="离职" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格卡片 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          员工列表
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column prop="empName" label="姓名" min-width="160">
          <template #default="{ row }">
            <div class="emp-cell">
              <div class="emp-avatar" :class="{ 'is-off': row.status === 0 }">{{ row.empName?.charAt(0) }}</div>
              <span class="emp-name">{{ row.empName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" min-width="140">
          <template #default="{ row }"><span class="link-text">{{ row.phone }}</span></template>
        </el-table-column>
        <el-table-column label="角色" min-width="120" align="center">
          <template #default="{ row }">
            <span class="role-tag" :class="`role-${(row.roleKey || '').toLowerCase()}`">
              {{ row.roleName || roleMap[row.roleKey] || row.roleKey || '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="银行卡" min-width="220">
          <template #default="{ row }">
            <template v-if="row.bankCardNo">
              <div class="card-cell">
                <el-icon><CreditCard /></el-icon>
                <span class="card-no">{{ maskedCard(row.bankCardNo) }}</span>
                <span v-if="row.bankName" class="bank-name">（{{ row.bankName }}）</span>
              </div>
            </template>
            <span v-else class="text-muted">未绑定</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
              <span class="status-dot" />
              {{ row.status === 1 ? '在职' : '离职' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="320" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="warning" link @click="handleResetPwd(row)">重置密码</el-button>
            <el-button :type="row.status === 1 ? 'info' : 'success'" link @click="handleToggleStatus(row)">
              {{ row.status === 1 ? '离职' : '在职' }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div class="emp-cell">
            <div class="emp-avatar" :class="{ 'is-off': row.status === 0 }">{{ row.empName?.charAt(0) }}</div>
            <span>{{ row.empName }}</span>
          </div>
          <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
            <span class="status-dot" />
            {{ row.status === 1 ? '在职' : '离职' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">手机号</span>
            <span class="responsive-card__value link-text">{{ row.phone }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">角色</span>
            <span class="responsive-card__value">
              <span class="role-tag" :class="`role-${(row.roleKey || '').toLowerCase()}`">
                {{ row.roleName || roleMap[row.roleKey] || row.roleKey || '-' }}
              </span>
            </span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">银行卡</span>
            <span class="responsive-card__value">
              <span v-if="row.bankCardNo">{{ maskedCard(row.bankCardNo) }}<span v-if="row.bankName" class="bank-name">（{{ row.bankName }}）</span></span>
              <span v-else class="text-muted">未绑定</span>
            </span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button type="warning" size="small" link @click="handleResetPwd(row)">重置密码</el-button>
          <el-button :type="row.status === 1 ? 'info' : 'success'" size="small" link @click="handleToggleStatus(row)">
            {{ row.status === 1 ? '离职' : '在职' }}
          </el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
        </template>
      </ResponsiveTable>

      <el-empty v-if="!loading && tableData.length === 0" description="暂无员工数据" />

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px">
      <div class="dialog-form-wrapper">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
          <el-form-item label="所属部门">
            <el-input :model-value="deptName" disabled />
          </el-form-item>
          <el-form-item label="姓名" prop="empName">
            <el-input v-model="form.empName" placeholder="请输入员工姓名" maxlength="20" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
          </el-form-item>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="银行卡号" prop="bankCardNo">
                <el-input v-model="form.bankCardNo" placeholder="请输入" maxlength="19" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开户银行" prop="bankName">
                <el-input v-model="form.bankName" placeholder="请输入" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-alert
            v-if="!form.id"
            type="info"
            :closable="false"
            show-icon
            title="新员工默认密码为 123456，员工首次登录后可自行修改"
            style="margin-top: 4px" />
        </el-form>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSubmit" :loading="submitLoading">确定</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { UserFilled, Refresh, RefreshLeft, Search, Plus, CreditCard } from '@element-plus/icons-vue'
import {
  getEmployeeList, addEmployee, updateEmployee, deleteEmployee,
  resetEmployeePassword, toggleEmployeeStatus, getDepartmentList
} from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const userStore = useUserStore()
const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增员工')
const tableData = ref([])
const formRef = ref(null)
let isMounted = true

// 从 userStore 获取部门主管的部门 ID；
// 若 userInfo 尚未加载（极端情况），回退到空，由后端 RoleGuard + 服务层兜底
const deptId = computed(() => userStore.deptId)
const deptName = ref('我的部门')

const roleMap = { EMPLOYEE: '普通员工', DEPT_MANAGER: '部门主管', FINANCE: '财务', ENTERPRISE_ADMIN: '企业管理员', PLATFORM_ADMIN: '平台管理员' }
const maskedCard = (no) => no ? '**** **** **** ' + no.slice(-4) : ''

const searchForm = reactive({ keyword: '', status: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })

const form = reactive({ id: null, empName: '', phone: '', bankCardNo: '', bankName: '' })
const rules = {
  empName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ]
}

const loadDeptName = async () => {
  if (!deptId.value) { deptName.value = '我的部门'; return }
  try {
    const res = await getDepartmentList()
    const depts = Array.isArray(res.data) ? res.data : []
    const dept = depts.find(d => d.id === deptId.value)
    if (dept) deptName.value = dept.deptName
  } catch { deptName.value = '我的部门' }
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getEmployeeList({
      keyword: searchForm.keyword, deptId: deptId.value, status: searchForm.status,
      page: pagination.page, size: pagination.size
    })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
    }
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { searchForm.keyword = ''; searchForm.status = null; handleSearch() }
const handleAdd = () => { dialogTitle.value = '新增员工'; Object.assign(form, { id: null, empName: '', phone: '', bankCardNo: '', bankName: '' }); dialogVisible.value = true }
const handleEdit = (row) => { dialogTitle.value = '编辑员工 — ' + row.empName; Object.assign(form, { id: row.id, empName: row.empName || '', phone: row.phone || '', bankCardNo: row.bankCardNo || '', bankName: row.bankName || '' }); dialogVisible.value = true }
const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    const dto = { ...form, deptId: deptId.value, status: 1 }
    if (form.id) await updateEmployee(dto); else await addEmployee(dto)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch (error) { if (error?.message) ElMessage.error(error.message) }
  finally { if (isMounted) submitLoading.value = false }
}
const handleToggleStatus = (row) => {
  const newStatus = row.status === 1 ? 0 : 1
  const label = newStatus === 0 ? '离职' : '在职'
  ElMessageBox.confirm(`确定将 ${row.empName} 标记为${label}吗？`, '状态变更', { type: 'warning' })
    .then(async () => { await toggleEmployeeStatus(row.id, newStatus); row.status = newStatus; ElMessage.success(`已标记为${label}`) })
    .catch(() => {})
}
const handleResetPwd = (row) => {
  ElMessageBox.confirm(`确定将 ${row.empName} 的密码重置为 123456 吗？`, '重置密码', { type: 'warning' })
    .then(async () => { await resetEmployeePassword(row.id); ElMessage.success('密码已重置') })
    .catch(() => {})
}
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定删除员工 ${row.empName} 吗？此操作不可恢复。`, '删除确认', {
    type: 'warning', confirmButtonText: '确定删除', confirmButtonClass: 'el-button--danger'
  }).then(async () => { await deleteEmployee(row.id); if (isMounted) { ElMessage.success('已删除'); loadData() } })
    .catch(() => {})
}

onMounted(async () => { isMounted = true; await loadDeptName(); loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.emp-cell { display: flex; align-items: center; gap: 10px; }
.emp-avatar {
  width: 32px; height: 32px; border-radius: 50%;
  background: linear-gradient(135deg, $brand-primary 0%, $brand-primary-2 100%);
  color: #fff; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
  font-size: 14px; flex-shrink: 0;
  &.is-off { background: $gray-300; color: $gray-500; }
}
.emp-name { color: $gray-900; font-weight: 500; }

.role-tag {
  display: inline-flex; align-items: center;
  padding: 2px 10px; border-radius: 4px;
  font-size: 12px; font-weight: 500;
  background: $gray-100; color: $gray-600;
  &.role-dept_manager { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
  &.role-finance, &.role-enterprise_admin { background: rgba(239, 68, 68, 0.1); color: $brand-danger; }
  &.role-platform_admin { background: rgba(124, 58, 237, 0.1); color: $brand-primary-2; }
}

.card-cell { display: inline-flex; align-items: center; gap: 6px; color: $gray-700; .el-icon { color: $brand-primary; font-size: 13px; } }
.card-no { font-family: 'SF Mono', Menlo, Consolas, monospace; font-size: 13px; }
.bank-name { font-size: 12px; color: $gray-500; }

.link-text { color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace; font-size: 13px; }
.text-muted { color: $gray-400; }

.status-dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; margin-right: 6px; flex-shrink: 0; }

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }

// 弹窗内表单样式
.dialog-form-wrapper {
  :deep(.el-form-item) {
    margin-bottom: 20px;
  }
  :deep(.el-form-item:last-child) {
    margin-bottom: 0;
  }
  :deep(.el-form-item__label) {
    color: $gray-700;
    font-weight: 500;
    padding-bottom: 8px !important;
    line-height: 1.4;
  }
  :deep(.el-form-item__content) {
    line-height: 36px;
    font-size: 14px;
  }
  :deep(.el-row) {
    margin-left: -10px !important;
    margin-right: -10px !important;
    .el-col {
      padding-left: 10px !important;
      padding-right: 10px !important;
    }
  }
}

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}
</style>
