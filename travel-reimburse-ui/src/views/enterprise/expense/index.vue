<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Document /></el-icon>
        </div>
        <div>
          <div class="page-header__title">报销管理</div>
          <div class="page-header__desc">查看企业全员报销单据，仅供查阅不可修改审批</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="申请人">
          <el-input v-model="searchForm.empName" placeholder="请输入姓名" clearable style="width: 160px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="部门">
          <el-select v-model="searchForm.deptId" placeholder="全部" clearable style="width: 160px">
            <el-option v-for="d in deptList" :key="d.id" :label="d.deptName" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关账月份">
          <el-input v-model="searchForm.closeMonth" placeholder="如 2026-07" clearable style="width: 130px" />
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="searchForm.keyword" placeholder="报销单号" clearable style="width: 160px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          报销单（企业全员）
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <span class="table-tip">仅可查看，不可修改</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
          <el-table-column prop="billNo" label="单据编号" min-width="180">
            <template #default="{ row }"><span class="link-text">{{ row.billNo }}</span></template>
          </el-table-column>
          <el-table-column prop="empName" label="申请人" min-width="100" />
          <el-table-column prop="deptName" label="部门" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">
              <div v-if="row.deptName" class="dept-cell">
                <div class="dept-cell-icon"><el-icon><OfficeBuilding /></el-icon></div>
                <span>{{ row.deptName }}</span>
              </div>
              <span v-else class="text-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="travelAddr" label="出差地点" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="row.travelAddr">{{ row.travelAddr }}</span>
              <span v-else class="text-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="totalAmount" label="金额" min-width="130" align="right">
            <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() || '0.00' }}</span></template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="110" align="center">
            <template #default="{ row }">
              <span class="status-tag" :class="billStatusClass(row.status)">
                <span class="status-dot" />
                {{ statusLabel(row.status) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="closeMonth" label="关账月" width="110" align="center">
            <template #default="{ row }">
              <span v-if="row.closeMonth" class="month-cell">
                <el-icon><Calendar /></el-icon>
                {{ row.closeMonth }}
              </span>
              <span v-else class="text-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" align="center" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click="handleView(row)">查看</el-button>
            </template>
          </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.billNo }}</span>
          <span class="status-tag" :class="billStatusClass(row.status)">
            <span class="status-dot" />
            {{ statusLabel(row.status) }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">申请人</span>
            <span class="responsive-card__value">{{ row.empName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">部门</span>
            <span class="responsive-card__value">{{ row.deptName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">出差地点</span>
            <span class="responsive-card__value">{{ row.travelAddr || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">金额</span>
            <span class="responsive-card__value money">¥{{ row.totalAmount?.toLocaleString() || '0.00' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">关账月</span>
            <span class="responsive-card__value">{{ row.closeMonth || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">提交时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" @click="handleView(row)">查看</el-button>
        </template>
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { View, Search, Refresh, RefreshLeft, Document, OfficeBuilding, Calendar } from '@element-plus/icons-vue'
import { getEnterpriseBillPage, getDepartmentList } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const router = useRouter()
const loading = ref(false)
let isMounted = true

const searchForm = reactive({
  empName: '', deptId: null, status: null,
  minAmount: null, maxAmount: null, closeMonth: '', keyword: ''
})
const pagination = reactive({ page: 1, size: 10, total: 0 })
const tableData = ref([])
const deptList = ref([])

const statusOptions = [
  { value: 0, label: '待提交' },
  { value: 1, label: '审批中' },
  { value: 3, label: '待付款' },
  { value: 4, label: '已驳回' },
  { value: 5, label: '已作废' },
  { value: 6, label: '已付款' }
]
const statusLabel = (s) => {
  const n = Number(s)
  if (n === 1 || n === 2) return '审批中'
  return statusOptions.find(o => o.value === n)?.label || '-'
}
const billStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'
  if (s === 1 || s === 2 || s === 3) return 'status-processing'
  if (s === 4) return 'status-rejected'
  if (s === 5) return 'status-cancelled'
  if (s === 6) return 'status-paid'
  return 'status-pending'
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      empName: searchForm.empName || undefined,
      deptId: searchForm.deptId || undefined,
      status: searchForm.status ?? undefined,
      minAmount: searchForm.minAmount || undefined,
      maxAmount: searchForm.maxAmount || undefined,
      closeMonth: searchForm.closeMonth || undefined,
      keyword: searchForm.keyword || undefined,
      page: pagination.page, size: pagination.size
    }
    const res = await getEnterpriseBillPage(params)
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const loadDepts = async () => {
  try {
    const res = await getDepartmentList()
    if (isMounted) deptList.value = Array.isArray(res.data) ? res.data : []
  } catch { if (isMounted) deptList.value = [] }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => {
  Object.assign(searchForm, { empName: '', deptId: null, status: null, closeMonth: '', keyword: '' })
  handleSearch()
}
const handleView = (row) => router.push({ path: '/enterprise-view/expense-detail', query: { id: row.id } })

onMounted(() => { loadDepts(); loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column;
    align-items: stretch;
    gap: 12px;
    padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; }
  }
}

.dept-cell { display: flex; align-items: center; gap: 6px; }
.dept-cell-icon {
  width: 22px; height: 22px; border-radius: 5px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
  color: $brand-primary;
  display: flex; align-items: center; justify-content: center;
  font-size: 12px; flex-shrink: 0;
}

.link-text {
  color: $gray-900; font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
  cursor: pointer;
  &:hover { color: $brand-primary; }
}
.text-muted { color: $gray-400; }
.table-tip { font-size: 12px; color: $gray-500; }
</style>