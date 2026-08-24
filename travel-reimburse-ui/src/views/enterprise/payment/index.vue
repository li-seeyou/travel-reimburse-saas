<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><CreditCard /></el-icon>
        </div>
        <div>
          <div class="page-header__title">付款管理</div>
          <div class="page-header__desc">查看企业全员付款记录（财务视角的付款台账只读视图）</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 汇总条 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-primary"><List /></el-icon>
        <div>
          <div class="summary-value">{{ pagination.total }}</div>
          <div class="summary-label">付款单总数</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-success"><CircleCheck /></el-icon>
        <div>
          <div class="summary-value">{{ successCount }}</div>
          <div class="summary-label">付款成功</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-warning"><Loading /></el-icon>
        <div>
          <div class="summary-value">{{ processingCount }}</div>
          <div class="summary-label">处理中</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-danger"><CircleClose /></el-icon>
        <div>
          <div class="summary-value">{{ failCount }}</div>
          <div class="summary-label">失败</div>
        </div>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="付款状态">
          <el-select v-model="searchForm.payStatus" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="付款人">
          <el-input v-model="searchForm.financeEmpName" placeholder="财务姓名" clearable style="width: 160px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="付款时间">
          <el-date-picker v-model="dateRange" type="daterange" range-separator="-"
            start-placeholder="开始" end-placeholder="结束" value-format="YYYY-MM-DD" style="width: 240px" />
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="searchForm.keyword" placeholder="付款单号" clearable style="width: 200px" @keyup.enter="handleSearch" />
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
          付款记录（企业全员）
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <span class="table-tip">仅可查看，不可操作</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column prop="paymentNo" label="付款单号" min-width="180">
          <template #default="{ row }"><span class="link-text">{{ row.paymentNo }}</span></template>
        </el-table-column>
        <el-table-column prop="billNo" label="报销单号" min-width="170">
          <template #default="{ row }">
            <el-button v-if="row.billNo" type="primary" link @click="goBill(row)">{{ row.billNo }}</el-button>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="payeeName" label="收款人" min-width="100">
          <template #default="{ row }">
            <span v-if="row.payeeName">{{ row.payeeName }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="financeEmpName" label="付款人" min-width="100">
          <template #default="{ row }">
            <span v-if="row.financeEmpName">{{ row.financeEmpName }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="payAmount" label="付款金额" min-width="130" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.payAmount?.toLocaleString() || '0.00' }}</span></template>
        </el-table-column>
        <el-table-column prop="payStatus" label="状态" width="110" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="payStatusClass(row.payStatus)">
              <span class="status-dot" />
              {{ statusLabel(row.payStatus) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="cardNoSnapshot" label="付款卡号" min-width="180">
          <template #default="{ row }">
            <span v-if="row.cardNoSnapshot" class="bank-serial">{{ row.cardNoSnapshot }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="payTime" label="付款时间" min-width="170">
          <template #default="{ row }">
            <span v-if="row.payTime">{{ formatDateTime(row.payTime, 'YYYY-MM-DD HH:mm') }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.paymentNo }}</span>
          <span class="status-tag" :class="payStatusClass(row.payStatus)">
            <span class="status-dot" />
            {{ statusLabel(row.payStatus) }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">付款金额</span>
            <span class="responsive-card__value money">¥{{ row.payAmount?.toLocaleString() || '0.00' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">收款人</span>
            <span class="responsive-card__value">{{ row.payeeName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">付款人</span>
            <span class="responsive-card__value">{{ row.financeEmpName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销单</span>
            <span class="responsive-card__value">{{ row.billNo || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">付款卡号</span>
            <span class="responsive-card__value">{{ row.cardNoSnapshot || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">付款时间</span>
            <span class="responsive-card__value">{{ row.payTime ? formatDateTime(row.payTime, 'YYYY-MM-DD HH:mm') : '—' }}</span>
          </div>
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
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { View, Search, Refresh, RefreshLeft, CreditCard, List, CircleCheck, CircleClose, Loading } from '@element-plus/icons-vue'
import { getEnterprisePaymentPage } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const router = useRouter()
const loading = ref(false)
let isMounted = true

const searchForm = reactive({ payStatus: null, financeEmpName: '', keyword: '' })
const dateRange = ref([])
const pagination = reactive({ page: 1, size: 10, total: 0 })
const tableData = ref([])

const statusOptions = [
  { value: 0, label: '待付款' }, { value: 1, label: '付款成功' },
  { value: 2, label: '付款失败' }, { value: 3, label: '银行处理中' }
]
const statusLabel = (s) => statusOptions.find(o => o.value === s)?.label || '-'
const payStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'
  if (s === 1) return 'status-paid'
  if (s === 2) return 'status-rejected'
  if (s === 3) return 'status-processing'
  return 'status-pending'
}

const successCount = computed(() => tableData.value.filter(r => r.payStatus === 1).length)
const processingCount = computed(() => tableData.value.filter(r => [0, 3].includes(r.payStatus)).length)
const failCount = computed(() => tableData.value.filter(r => r.payStatus === 2).length)

const loadData = async () => {
  loading.value = true
  try {
    const params = {
      payStatus: searchForm.payStatus ?? undefined,
      keyword: searchForm.keyword || undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined,
      page: pagination.page, size: pagination.size
    }
    const res = await getEnterprisePaymentPage(params)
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
  Object.assign(searchForm, { payStatus: null, financeEmpName: '', keyword: '' })
  dateRange.value = []
  handleSearch()
}
const goBill = (row) => router.push({ path: '/enterprise-view/expense-detail', query: { id: row.billId } })

onMounted(() => { loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.summary-bar {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 18px 24px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  gap: 28px;
  flex-wrap: wrap;

  .summary-item { display: flex; align-items: center; gap: 12px; }
  .summary-icon {
    width: 40px; height: 40px; border-radius: 10px;
    display: flex; align-items: center; justify-content: center; font-size: 20px;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-success { background: rgba(16, 185, 129, 0.1); color: $brand-success; }
    &.icon-warning { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
    &.icon-danger { background: rgba(239, 68, 68, 0.1); color: $brand-danger; }
  }
  .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }
}

.link-text {
  color: $gray-900; font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}
.bank-serial {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  color: $gray-700; font-size: 13px;
}
.text-muted { color: $gray-400; }
.table-tip { font-size: 12px; color: $gray-500; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; }
  }
}
.summary-bar {
  @media (max-width: 767px) {
    gap: 14px; padding: 14px 16px;
    .summary-divider { display: none; }
    .summary-item { flex: 1 1 calc(50% - 14px); min-width: 130px; }
    .summary-icon { width: 34px; height: 34px; font-size: 16px; }
    .summary-value { font-size: 17px; }
  }
}
</style>
