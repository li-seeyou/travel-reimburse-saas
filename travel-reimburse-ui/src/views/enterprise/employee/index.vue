<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><User /></el-icon>
        </div>
        <div>
          <div class="page-header__title">员工管理</div>
          <div class="page-header__desc">维护企业员工账号、角色与开户行信息，按部门分组管理</div>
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
          <el-input v-model="searchForm.keyword" placeholder="姓名 / 手机号 / 银行卡" clearable style="width: 220px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 140px">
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

    <!-- 汇总条 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-primary"><User /></el-icon>
        <div>
          <div class="summary-value">{{ totalCount }}</div>
          <div class="summary-label">名员工</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-info"><OfficeBuilding /></el-icon>
        <div>
          <div class="summary-value">{{ groupedList.length }}</div>
          <div class="summary-label">个部门</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-success"><CircleCheck /></el-icon>
        <div>
          <div class="summary-value">{{ activeCount }}</div>
          <div class="summary-label">在职</div>
        </div>
      </div>
    </div>

    <!-- 部门分组列表 -->
    <div v-if="!loading && groupedList.length === 0" class="empty-wrap">
      <el-empty description="暂无员工数据" />
    </div>

    <div v-else class="dept-list">
      <div v-for="group in groupedList" :key="group.deptId" class="dept-card">
        <div class="dept-card-header" @click="toggleGroup(group.deptId)">
          <div class="dept-title">
            <div class="dept-icon">
              <el-icon><OfficeBuilding /></el-icon>
            </div>
            <span class="dept-name">{{ group.deptName }}</span>
            <span class="list-meta">共 {{ group.employees.length }} 人</span>
            <span v-if="group.activeCount < group.employees.length" class="status-tag status-approved">
              <span class="status-dot" /> 在职 {{ group.activeCount }}
            </span>
          </div>
          <el-icon class="arrow" :class="{ expanded: expandedSet.has(group.deptId) }">
            <ArrowDown />
          </el-icon>
        </div>

        <el-collapse-transition>
          <div v-show="expandedSet.has(group.deptId)" class="dept-card-body">
            <ResponsiveTable :data="group.employees" size="small" style="width: 100%">
              <template #columns>
              <el-table-column prop="empName" label="员工姓名" min-width="100" />
              <el-table-column prop="phone" label="手机号" min-width="130" />
              <el-table-column prop="deptManagerName" label="部门主管" min-width="100">
                <template #default="{ row }">
                  <span v-if="row.deptManagerName">{{ row.deptManagerName }}</span>
                  <span v-else class="text-muted">—</span>
                </template>
              </el-table-column>
              <el-table-column prop="roleKey" label="角色" min-width="120">
                <template #default="{ row }">
                  <el-tag size="small" effect="plain">{{ row.roleName || roleMap[row.roleKey] || row.roleKey || '—' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="bankName" label="开户银行" min-width="120">
                <template #default="{ row }">
                  <span v-if="row.bankName" class="bank-pill">{{ row.bankName }}</span>
                  <span v-else class="text-muted">—</span>
                </template>
              </el-table-column>
              <el-table-column prop="bankCardNo" label="银行卡号" min-width="180">
                <template #default="{ row }">
                  <span v-if="row.bankCardNo" class="bank-serial">{{ row.bankCardNo }}</span>
                  <span v-else class="text-muted">—</span>
                </template>
              </el-table-column>
              <el-table-column prop="status" label="状态" width="90" align="center">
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
              <el-table-column label="操作" width="280" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
                  <el-button type="warning" link @click="handleResetPwd(row)">重置密码</el-button>
                  <el-button :type="row.status === 1 ? 'info' : 'success'" link @click="handleToggleStatus(row)">
                    {{ row.status === 1 ? '设为离职' : '设为在职' }}
                  </el-button>
                  <el-button type="danger" link @click="handleDelete(row)">删除</el-button>
                </template>
              </el-table-column>
              </template>

              <template #card-header="{ row }">
                <span class="link-text">{{ row.empName || '—' }}</span>
                <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
                  <span class="status-dot" />
                  {{ row.status === 1 ? '在职' : '离职' }}
                </span>
              </template>

              <template #card-body="{ row }">
                <div class="responsive-card__row">
                  <span class="responsive-card__label">手机号</span>
                  <span class="responsive-card__value">{{ row.phone || '—' }}</span>
                </div>
                <div class="responsive-card__row">
                  <span class="responsive-card__label">角色</span>
                  <span class="responsive-card__value">{{ row.roleName || roleMap[row.roleKey] || row.roleKey || '—' }}</span>
                </div>
                <div class="responsive-card__row">
                  <span class="responsive-card__label">部门主管</span>
                  <span class="responsive-card__value">{{ row.deptManagerName || '—' }}</span>
                </div>
                <div class="responsive-card__row">
                  <span class="responsive-card__label">开户银行</span>
                  <span class="responsive-card__value">{{ row.bankName || '—' }}</span>
                </div>
                <div class="responsive-card__row responsive-card__full">
                  <span class="responsive-card__label">银行卡号</span>
                  <span class="responsive-card__value bank-serial">{{ row.bankCardNo || '—' }}</span>
                </div>
                <div class="responsive-card__row">
                  <span class="responsive-card__label">创建时间</span>
                  <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
                </div>
              </template>

              <template #card-actions="{ row }">
                <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
                <el-button type="warning" size="small" link @click="handleResetPwd(row)">重置密码</el-button>
                <el-button :type="row.status === 1 ? 'info' : 'success'" size="small" link @click="handleToggleStatus(row)">
                  {{ row.status === 1 ? '设为离职' : '设为在职' }}
                </el-button>
                <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
              </template>
            </ResponsiveTable>
          </div>
        </el-collapse-transition>
      </div>
    </div>

    <div class="table-pagination">
      <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
        :total="pagination.total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadData" @current-change="loadData" />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="员工姓名" prop="empName">
          <el-input v-model="form.empName" placeholder="请输入员工姓名" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="所属部门" prop="deptId">
          <el-select v-model="form.deptId" placeholder="请选择部门" style="width: 100%">
            <el-option v-for="dept in deptList" :key="dept.id" :label="dept.deptName" :value="dept.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="form.roleId" placeholder="请选择角色" style="width: 100%">
            <el-option v-for="role in roleList" :key="role.id" :label="role.roleName" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="银行卡号" prop="bankCardNo">
          <el-input v-model="form.bankCardNo" placeholder="请输入银行卡号" />
        </el-form-item>
        <el-form-item label="开户银行" prop="bankName">
          <el-input v-model="form.bankName" placeholder="请输入开户银行" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password" v-if="!form.id">
          <el-input v-model="form.password" type="password" placeholder="请输入初始密码" show-password />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">在职</el-radio>
            <el-radio :label="0">离职</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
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
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  User, OfficeBuilding, CircleCheck, ArrowDown,
  Search, Refresh, RefreshLeft, Plus
} from '@element-plus/icons-vue'
import {
  getEmployeeList, addEmployee, updateEmployee, deleteEmployee,
  resetEmployeePassword, toggleEmployeeStatus, getDepartmentList, getRoleList
} from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增员工')
const tableData = ref([])
const deptList = ref([])
let isMounted = true
const roleList = ref([])
const roleMap = ref({})
const formRef = ref(null)
const route = useRoute()
const expandedSet = ref(new Set())

const searchForm = reactive({ keyword: '', status: null })
const pagination = reactive({ page: 1, size: 50, total: 0 })
const form = reactive({
  id: null, empName: '', phone: '', deptId: null, roleId: null,
  password: '', bankCardNo: '', bankName: '', status: 1
})
const rules = {
  empName: [{ required: true, message: '请输入员工姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入手机号', trigger: 'blur' }],
  deptId: [{ required: true, message: '请选择部门', trigger: 'change' }],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' }
  ]
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getEmployeeList({
      keyword: searchForm.keyword, deptId: searchForm.deptId,
      status: searchForm.status, page: pagination.page, size: pagination.size
    })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 50
    }
  } catch (error) { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const loadDepts = async () => {
  try {
    const res = await getDepartmentList()
    if (isMounted) deptList.value = Array.isArray(res.data) ? res.data : []
  } catch { if (isMounted) deptList.value = [] }
}

const loadRoles = async () => {
  try {
    const res = await getRoleList()
    if (isMounted) {
      const list = Array.isArray(res.data) ? res.data : []
      roleList.value = list.filter(r => r.roleKey !== 'ENTERPRISE_ADMIN' && r.roleKey !== 'PLATFORM_ADMIN')
      roleMap.value = list.reduce((map, role) => {
        map[role.roleKey] = role.roleName
        return map
      }, {})
    }
  } catch { if (isMounted) roleList.value = [] }
}

const groupedList = computed(() => {
  const map = new Map()
  for (const emp of tableData.value) {
    const key = emp.deptId ?? 0
    if (!map.has(key)) {
      map.set(key, { deptId: key, deptName: emp.deptName || '未分配部门', employees: [], activeCount: 0 })
    }
    const group = map.get(key)
    group.employees.push(emp)
    if (emp.status === 1) group.activeCount++
  }
  return Array.from(map.values()).sort((a, b) => {
    if (a.deptId === 0) return 1
    if (b.deptId === 0) return -1
    return a.deptId - b.deptId
  })
})

const totalCount = computed(() => tableData.value.length)
const activeCount = computed(() => tableData.value.filter(e => e.status === 1).length)

const toggleGroup = (deptId) => {
  if (expandedSet.value.has(deptId)) expandedSet.value.delete(deptId)
  else expandedSet.value.add(deptId)
  expandedSet.value = new Set(expandedSet.value)
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { Object.assign(searchForm, { keyword: '', status: null }); handleSearch() }

const handleAdd = () => {
  dialogTitle.value = '新增员工'
  Object.assign(form, {
    id: null, empName: '', phone: '', deptId: null, roleId: null,
    password: '', bankCardNo: '', bankName: '', status: 1
  })
  dialogVisible.value = true
}
const handleEdit = (row) => { dialogTitle.value = '编辑员工'; Object.assign(form, row); dialogVisible.value = true }

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    form.id ? await updateEmployee(form) : await addEmployee(form)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch (error) { console.error(error) }
  finally { if (isMounted) submitLoading.value = false }
}

const handleResetPwd = async (row) => {
  try {
    await ElMessageBox.confirm('确定要重置该员工密码吗？', '提示', { type: 'warning' })
    await resetEmployeePassword(row.id)
    if (isMounted) ElMessage.success('密码已重置为默认密码')
  } catch {}
}
const handleToggleStatus = async (row) => {
  const action = row.status === 1 ? '离职' : '在职'
  try {
    await ElMessageBox.confirm(`确定要将该员工设为${action}吗？`, '提示', { type: 'warning' })
    await toggleEmployeeStatus(row.id, row.status === 1 ? 0 : 1)
    if (isMounted) { ElMessage.success('操作成功'); loadData() }
  } catch {}
}
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除该员工吗？', '提示', { type: 'error' })
    await deleteEmployee(row.id)
    if (isMounted) { ElMessage.success('删除成功'); loadData() }
  } catch {}
}

watch(() => route.query, (query) => { if (query.action === 'add') handleAdd() }, { immediate: true })

watch(groupedList, (list) => {
  expandedSet.value = new Set(list.map(g => g.deptId))
}, { immediate: true })

onMounted(() => { loadData(); loadDepts(); loadRoles() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

// 汇总条
.summary-bar {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 18px 24px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  gap: 28px;

  .summary-item { display: flex; align-items: center; gap: 12px; }
  .summary-icon {
    width: 40px; height: 40px; border-radius: 10px;
    display: flex; align-items: center; justify-content: center;
    font-size: 20px;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-success { background: rgba(16, 185, 129, 0.1); color: $brand-success; }
  }
  .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }
}

// 部门分组
.dept-list { display: flex; flex-direction: column; gap: 14px; }
.dept-card {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  overflow: hidden;
}
.dept-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 24px;
  cursor: pointer;
  user-select: none;
  transition: background 0.2s;
  border-bottom: 1px solid $gray-100;
}
.dept-card-header:hover { background: $gray-50; }
.dept-title { display: flex; align-items: center; gap: 12px; }
.dept-icon {
  width: 32px; height: 32px; border-radius: 8px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
  color: $brand-primary;
  display: flex; align-items: center; justify-content: center;
  font-size: 16px;
}
.dept-name { font-size: 15px; font-weight: 600; color: $gray-900; }
.arrow { color: $gray-400; transition: transform 0.25s; }
.arrow.expanded { transform: rotate(180deg); color: $brand-primary; }
.dept-card-body { padding: 0 20px 16px; }

.bank-pill {
  display: inline-block;
  background: $gray-50;
  color: $gray-700;
  padding: 2px 10px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 500;
}
.bank-serial {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  color: $gray-700;
  font-size: 13px;
}
.text-muted { color: $gray-400; }
.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }
.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.empty-wrap { background: #fff; border-radius: $radius-md; padding: 60px 0; box-shadow: $shadow-card; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}
</style>
