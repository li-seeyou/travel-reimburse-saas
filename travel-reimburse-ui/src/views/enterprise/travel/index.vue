<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Position /></el-icon>
        </div>
        <div>
          <div class="page-header__title">出差管理</div>
          <div class="page-header__desc">查看企业全员出差申请，仅供查阅不可修改</div>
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
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="提交时间">
          <el-date-picker v-model="dateRange" type="daterange" range-separator="-"
            start-placeholder="开始" end-placeholder="结束" value-format="YYYY-MM-DD" style="width: 240px" />
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="searchForm.keyword" placeholder="出差地点 / 事由" clearable style="width: 200px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          出差申请（企业全员）
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column prop="id" label="单号" min-width="80" />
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
        <el-table-column label="出差时间" min-width="200">
          <template #default="{ row }">
            <div v-if="row.travelStart && row.travelEnd" class="date-cell">
              <el-icon><Calendar /></el-icon>
              <span>{{ formatRange(row.travelStart, row.travelEnd) }}</span>
              <span class="date-days">· {{ computeDays(row) }} 天</span>
            </div>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="estimateAmount" label="预估费用" min-width="120" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.estimateAmount?.toLocaleString() || '0.00' }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="travelStatusClass(row.status)">
              <span class="status-dot" />
              {{ statusLabel(row.status) }}
            </span>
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
          <span>#{{ row.id }}</span>
          <span class="status-tag" :class="travelStatusClass(row.status)">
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
            <span class="responsive-card__label">出差时间</span>
            <span class="responsive-card__value" v-if="row.travelStart && row.travelEnd">
              {{ formatRange(row.travelStart, row.travelEnd) }} · {{ computeDays(row) }}天
            </span>
            <span class="responsive-card__value" v-else>—</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">预估费用</span>
            <span class="responsive-card__value money">¥{{ row.estimateAmount?.toLocaleString() || '0.00' }}</span>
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
import { View, Search, Refresh, RefreshLeft, Position, OfficeBuilding, Calendar } from '@element-plus/icons-vue'
import { getEnterpriseTravelPage } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const router = useRouter()
const loading = ref(false)
let isMounted = true

const searchForm = reactive({ empName: '', status: null, keyword: '' })
const dateRange = ref([])
const pagination = reactive({ page: 1, size: 10, total: 0 })
const tableData = ref([])

const statusOptions = [
  { value: 0, label: '草稿' }, { value: 1, label: '审批中' },
  { value: 2, label: '已通过' }, { value: 3, label: '已驳回' }
]
const statusLabel = (s) => statusOptions.find(o => o.value === s)?.label || '-'
const travelStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'
  if (s === 1) return 'status-processing'
  if (s === 2) return 'status-approved'
  if (s === 3) return 'status-rejected'
  return 'status-pending'
}

const formatRange = (start, end) => `${start} ~ ${end}`
const computeDays = (row) => {
  if (!row.travelStart || !row.travelEnd) return 0
  const days = Math.round((new Date(row.travelEnd) - new Date(row.travelStart)) / (24 * 3600 * 1000)) + 1
  return days > 0 ? days : 1
}

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      empName: searchForm.empName || undefined,
      status: searchForm.status ?? undefined,
      keyword: searchForm.keyword || undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined,
      page: pagination.page, size: pagination.size
    }
    const res = await getEnterpriseTravelPage(params)
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => {
  Object.assign(searchForm, { empName: '', status: null, keyword: '' })
  dateRange.value = []
  handleSearch()
}
const handleView = (row) => router.push({ path: '/enterprise-view/travel-detail', query: { id: row.id } })

onMounted(() => { loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }


.dept-cell { display: flex; align-items: center; gap: 6px; }
.dept-cell-icon {
  width: 22px; height: 22px; border-radius: 5px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
  color: $brand-primary;
  display: flex; align-items: center; justify-content: center;
  font-size: 12px; flex-shrink: 0;
}
.date-cell {
  display: inline-flex; align-items: center; gap: 6px;
  color: $gray-700; font-size: 13px;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  .el-icon { color: $gray-400; font-size: 12px; }
  .date-days {
    color: $brand-primary; font-weight: 500;
    background: rgba(91, 107, 245, 0.08);
    padding: 0 6px; border-radius: 4px;
  }
}
.text-muted { color: $gray-400; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; }
  }
}
</style>
