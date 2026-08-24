<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><Wallet /></el-icon></div>
        <div>
          <div class="page-header__title">我的到账</div>
          <div class="page-header__desc">查看个人累计与本月到账金额、笔数及历史流水</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadAll">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 汇总卡 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-primary"><Wallet /></el-icon>
        <div>
          <div class="summary-value">¥{{ Number(summary.totalIncome || 0).toLocaleString() }}</div>
          <div class="summary-label">累计到账金额</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-info"><Coin /></el-icon>
        <div>
          <div class="summary-value">¥{{ Number(summary.monthIncome || 0).toLocaleString() }}</div>
          <div class="summary-label">本月到账</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-success"><Document /></el-icon>
        <div>
          <div class="summary-value">{{ summary.totalCount || 0 }} 笔</div>
          <div class="summary-label">累计到账笔数</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-warning"><Clock /></el-icon>
        <div>
          <div class="summary-value small-text">{{ summary.lastIncomeTime ? formatDateTime(summary.lastIncomeTime, 'YYYY-MM-DD HH:mm') : '—' }}</div>
          <div class="summary-label">最近到账时间</div>
        </div>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="form">
        <el-form-item label="月份">
          <el-date-picker v-model="form.month" type="month" placeholder="全部月份" value-format="YYYY-MM" clearable style="width: 160px" />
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
          到账流水
          <span class="list-meta">共 {{ pagination.total }} 笔</span>
        </div>
        <div v-if="summary.empName" class="table-toolbar__actions">
          <span class="emp-tag">
            <el-icon><User /></el-icon>{{ summary.empName }}
          </span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column label="到账时间" min-width="170">
          <template #default="{ row }">
            <span class="month-cell"><el-icon><Clock /></el-icon>{{ formatDateTime(row.happenedTime, 'YYYY-MM-DD HH:mm') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="到账金额" min-width="160" align="right">
          <template #default="{ row }">
            <span class="income-amount">+¥{{ Number(row.amount || 0).toLocaleString() }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="bizNo" label="业务单号" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="link-text">{{ row.bizNo || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="cardName" label="付款企业卡" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cell-with-icon">
              <el-icon><CreditCard /></el-icon>
              <span>{{ row.cardName || '—' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="empCardNoSnapshot" label="收款卡号" min-width="180">
          <template #default="{ row }">
            <span class="link-text">{{ row.empCardNoSnapshot || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        </template>

        <template #card-header="{ row }">
          <span class="month-cell"><el-icon><Clock /></el-icon>{{ formatDateTime(row.happenedTime, 'YYYY-MM-DD HH:mm') }}</span>
          <span class="income-amount">+¥{{ Number(row.amount || 0).toLocaleString() }}</span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">业务单号</span>
            <span class="responsive-card__value link-text">{{ row.bizNo || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">付款企业卡</span>
            <span class="responsive-card__value">
              <el-icon style="color: var(--brand-primary); margin-right: 4px;"><CreditCard /></el-icon>
              {{ row.cardName || '—' }}
            </span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">收款卡号</span>
            <span class="responsive-card__value link-text">{{ row.empCardNoSnapshot || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">备注</span>
            <span class="responsive-card__value">{{ row.remark || '—' }}</span>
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
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { Wallet, Coin, Document, Clock, Refresh, RefreshLeft, Search, User, CreditCard } from '@element-plus/icons-vue'
import { getMyIncomeList, getMyIncomeSummary } from '@/api/finance'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
let isMounted = true
const tableData = ref([])
const summary = ref({ empId: null, empName: '', totalIncome: 0, monthIncome: 0, totalCount: 0, lastIncomeTime: null })

const form = reactive({ month: '' })
const pagination = reactive({ page: 1, size: 20, total: 0 })

const loadSummary = async () => {
  try {
    const res = await getMyIncomeSummary()
    if (isMounted && res && res.data) summary.value = { ...summary.value, ...res.data }
  } catch (e) { console.error('加载收入汇总失败', e) }
}

const loadData = async () => {
  loading.value = true
  try {
    const params = { ...form }
    if (!params.month) delete params.month
    const res = await getMyIncomeList({ ...params, page: pagination.page, size: pagination.size })
    if (isMounted) {
      const data = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
      tableData.value = data
      pagination.total = res.total || data.length
    }
  } catch (e) { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { form.month = ''; handleSearch() }
const loadAll = () => { loadSummary(); loadData() }

onMounted(() => loadAll())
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
  display: flex; align-items: center; gap: 28px; flex-wrap: wrap;

  .summary-item { display: flex; align-items: center; gap: 12px; }
  .summary-icon {
    width: 40px; height: 40px; border-radius: 10px;
    display: flex; align-items: center; justify-content: center; font-size: 20px;
    flex-shrink: 0;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-success { background: rgba(16, 185, 129, 0.1); color: $brand-success; }
    &.icon-warning { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
  }
  .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-value.small-text { font-size: 14px; font-weight: 600; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }

  // 移动端：2 列网格，分隔线隐藏
  @media (max-width: 767px) {
    padding: 14px 14px;
    gap: 12px;
    display: grid;
    grid-template-columns: 1fr 1fr;
    .summary-item { gap: 8px; }
    .summary-icon { width: 32px; height: 32px; font-size: 16px; }
    .summary-value { font-size: 16px; }
    .summary-value.small-text { font-size: 12px; }
    .summary-divider { display: none; }
  }
  @media (max-width: 360px) {
    grid-template-columns: 1fr;
  }
}

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.emp-tag {
  display: inline-flex; align-items: center; gap: 4px;
  background: rgba(91, 107, 245, 0.1); color: $brand-primary;
  padding: 2px 10px; border-radius: 4px;
  font-size: 12px; font-weight: 500;
  .el-icon { font-size: 12px; }
}

.cell-with-icon { display: inline-flex; align-items: center; gap: 6px; color: $gray-700; .el-icon { color: $brand-primary; font-size: 13px; } }
.link-text { color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace; font-size: 13px; }

.month-cell {
  display: inline-flex; align-items: center; gap: 4px;
  font-size: 13px; color: $gray-700;
  background: $gray-50; padding: 2px 8px; border-radius: 4px;
  .el-icon { font-size: 12px; color: $gray-400; }
}

.income-amount {
  color: $brand-success; font-weight: 600;
  font-variant-numeric: tabular-nums; font-size: 14px;
}
</style>
