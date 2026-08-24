<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><CircleCheck /></el-icon>
        </div>
        <div>
          <div class="page-header__title">我的审批</div>
          <div class="page-header__desc">处理待我审批的单据，查看历史审批记录</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="handleRefresh">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 汇总条 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-warning"><Bell /></el-icon>
        <div>
          <div class="summary-value">{{ pendingCount }}</div>
          <div class="summary-label">待审批</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-success"><CircleCheck /></el-icon>
        <div>
          <div class="summary-value">{{ approvedCount }}</div>
          <div class="summary-label">已通过</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-danger"><CircleClose /></el-icon>
        <div>
          <div class="summary-value">{{ rejectedCount }}</div>
          <div class="summary-label">已驳回</div>
        </div>
      </div>
    </div>

    <div class="audit-tabs">
      <el-tabs v-model="activeTab">
        <el-tab-pane name="pending">
          <template #label>
            <div class="tab-label">
              <el-icon><Bell /></el-icon><span>待审批</span>
              <span v-if="pendingCount > 0" class="tab-badge">{{ pendingCount }}</span>
            </div>
          </template>

          <div class="search-form">
            <el-form :inline="true" :model="searchForm">
              <el-form-item label="申请人">
                <el-input v-model="searchForm.empName" placeholder="请输入姓名" clearable style="width: 160px" @keyup.enter="handleSearch" />
              </el-form-item>
              <el-form-item label="单据编号">
                <el-input v-model="searchForm.billNo" placeholder="请输入单据编号" clearable style="width: 200px" @keyup.enter="handleSearch" />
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
                待审批列表
                <span class="list-meta">共 {{ pagination.total }} 条</span>
              </div>
              <div v-if="selectedRows.length > 0" class="table-toolbar__actions">
                <span class="selection-tip">已选 {{ selectedRows.length }} 条</span>
                <el-button type="success" @click="handleBatchApprove">
                  <el-icon><Check /></el-icon><span>批量同意</span>
                </el-button>
                <el-button type="danger" @click="handleBatchReject">
                  <el-icon><Close /></el-icon><span>批量驳回</span>
                </el-button>
              </div>
            </div>

            <ResponsiveTable :data="tableData" :loading="loading" @selection-change="handleSelectionChange">
              <template #columns>
              <el-table-column type="selection" width="50" :selectable="(row) => !row._closed" />
              <el-table-column prop="bizType" label="类型" width="110" align="center">
                <template #default="{ row }">
                  <span class="biz-type" :class="row.bizType === 1 ? 'biz-bill' : 'biz-travel'">
                    <el-icon><Document v-if="row.bizType === 1" /><Position v-else /></el-icon>
                    {{ row.bizType === 1 ? '报销单' : '出差申请' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column prop="billNo" label="单据编号" min-width="180">
                <template #default="{ row }"><span class="link-text">{{ row.billNo }}</span></template>
              </el-table-column>
              <el-table-column prop="travelAddr" label="出差地点" min-width="120" show-overflow-tooltip>
                <template #default="{ row }">
                  <span v-if="row.travelAddr">{{ row.travelAddr }}</span>
                  <span v-else class="text-muted">—</span>
                </template>
              </el-table-column>
              <el-table-column prop="empName" label="申请人" min-width="100" />
              <el-table-column prop="totalAmount" label="金额" min-width="130" align="right">
                <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
              </el-table-column>
              <el-table-column prop="createTime" label="提交时间" min-width="170">
                <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
              </el-table-column>
              <el-table-column label="操作" width="240" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button type="primary" link @click="handleView(row)">查看</el-button>
                  <el-button type="success" link @click="handleApprove(row)" :disabled="row._closed">同意</el-button>
                  <el-button type="danger" link @click="handleReject(row)" :disabled="row._closed">驳回</el-button>
                  <span v-if="row._closed" class="status-tag status-rejected" style="margin-left: 6px">
                    <span class="status-dot" />已关账
                  </span>
                </template>
              </el-table-column>
              </template>

              <template #card-header="{ row }">
                <span class="link-text">{{ row.billNo }}</span>
                <span class="biz-type" :class="row.bizType === 1 ? 'biz-bill' : 'biz-travel'">
                  <el-icon><Document v-if="row.bizType === 1" /><Position v-else /></el-icon>
                  {{ row.bizType === 1 ? '报销单' : '出差申请' }}
                </span>
              </template>

              <template #card-body="{ row }">
                <div class="responsive-card__row">
                  <span class="responsive-card__label">申请人</span>
                  <span class="responsive-card__value">{{ row.empName }}</span>
                </div>
                <div class="responsive-card__row">
                  <span class="responsive-card__label">金额</span>
                  <span class="responsive-card__value money">¥{{ row.totalAmount?.toLocaleString() }}</span>
                </div>
                <div class="responsive-card__row responsive-card__full">
                  <span class="responsive-card__label">出差地点</span>
                  <span class="responsive-card__value">{{ row.travelAddr || '—' }}</span>
                </div>
                <div class="responsive-card__row responsive-card__full">
                  <span class="responsive-card__label">提交时间</span>
                  <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
                </div>
              </template>

              <template #card-actions="{ row }">
                <el-button type="primary" size="small" link @click="handleView(row)">查看</el-button>
                <el-button v-if="!row._closed" type="success" size="small" link @click="handleApprove(row)">同意</el-button>
                <el-button v-if="!row._closed" type="danger" size="small" link @click="handleReject(row)">驳回</el-button>
              </template>
            </ResponsiveTable>

            <div class="table-pagination">
              <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
                :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                @size-change="loadData" @current-change="loadData" />
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane name="audited">
          <template #label>
            <div class="tab-label">
              <el-icon><Finished /></el-icon><span>已审批</span>
            </div>
          </template>

          <div class="table-container">
            <div class="table-toolbar">
              <div class="table-toolbar__title">
                已审批列表
                <span class="list-meta">共 {{ auditedPagination.total }} 条</span>
              </div>
            </div>

<ResponsiveTable :data="auditedData" :loading="auditedLoading">
            <template #columns>
            <el-table-column prop="billNo" label="单据编号" min-width="180">
              <template #default="{ row }"><span class="link-text">{{ row.billNo }}</span></template>
            </el-table-column>
            <el-table-column prop="empName" label="申请人" min-width="100" />
            <el-table-column prop="totalAmount" label="报销金额" min-width="130" align="right">
              <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
            </el-table-column>
            <el-table-column prop="auditResult" label="审批结果" width="120" align="center">
              <template #default="{ row }">
                <span class="status-tag" :class="row.auditResult === 1 ? 'status-approved' : 'status-rejected'">
                  <span class="status-dot" />
                  {{ row.auditResult === 1 ? '同意' : '驳回' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="auditOpinion" label="审批意见" min-width="200" show-overflow-tooltip />
            <el-table-column prop="auditTime" label="审批时间" min-width="170">
              <template #default="{ row }">{{ formatDateTime(row.auditTime, 'YYYY-MM-DD HH:mm') }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="center" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="handleView(row)">查看</el-button>
              </template>
            </el-table-column>
            </template>

            <template #card-header="{ row }">
              <span class="link-text">{{ row.billNo }}</span>
              <span class="status-tag" :class="row.auditResult === 1 ? 'status-approved' : 'status-rejected'">
                <span class="status-dot" />
                {{ row.auditResult === 1 ? '同意' : '驳回' }}
              </span>
            </template>

            <template #card-body="{ row }">
              <div class="responsive-card__row">
                <span class="responsive-card__label">申请人</span>
                <span class="responsive-card__value">{{ row.empName }}</span>
              </div>
              <div class="responsive-card__row">
                <span class="responsive-card__label">报销金额</span>
                <span class="responsive-card__value money">¥{{ row.totalAmount?.toLocaleString() }}</span>
              </div>
              <div class="responsive-card__row responsive-card__full">
                <span class="responsive-card__label">审批意见</span>
                <span class="responsive-card__value">{{ row.auditOpinion || '—' }}</span>
              </div>
              <div class="responsive-card__row responsive-card__full">
                <span class="responsive-card__label">审批时间</span>
                <span class="responsive-card__value">{{ formatDateTime(row.auditTime, 'YYYY-MM-DD HH:mm') }}</span>
              </div>
            </template>

            <template #card-actions="{ row }">
              <el-button type="primary" size="small" link @click="handleView(row)">查看</el-button>
            </template>
          </ResponsiveTable>

            <div class="table-pagination">
              <el-pagination v-model:current-page="auditedPagination.page" v-model:page-size="auditedPagination.size"
                :total="auditedPagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                @size-change="loadAuditedData" @current-change="loadAuditedData" />
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="auditDialogVisible" :title="auditDialogTitle" width="520px">
      <el-form ref="auditFormRef" :model="auditForm" label-width="100px">
        <el-form-item label="单据编号"><el-input :value="currentRow?.billNo" disabled /></el-form-item>
        <el-form-item label="金额"><span class="money">¥{{ currentRow?.totalAmount?.toLocaleString() }}</span></el-form-item>
        <el-form-item label="审批意见" prop="auditOpinion">
          <el-input v-model="auditForm.auditOpinion" type="textarea" :rows="3"
            :placeholder="auditDialogTitle === '同意' ? '选填审批意见' : '请输入驳回原因'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="auditDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleAuditSubmit" :loading="submitLoading">
            {{ auditDialogTitle === '同意' ? '确认同意' : '确认驳回' }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="viewDialogVisible" title="单据详情" width="800px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="业务类型">
          <span class="biz-type" :class="viewData.bizType === 1 ? 'biz-bill' : 'biz-travel'">
            <el-icon><Document v-if="viewData.bizType === 1" /><Position v-else /></el-icon>
            {{ viewData.bizType === 1 ? '报销单' : '出差申请' }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="单据编号">{{ viewData.billNo }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ viewData.empName }}</el-descriptions-item>
        <el-descriptions-item label="金额"><span class="money">¥{{ viewData.totalAmount?.toLocaleString() }}</span></el-descriptions-item>
        <el-descriptions-item label="出差地点" v-if="viewData.travelAddr">{{ viewData.travelAddr }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ formatDateTime(viewData.createTime, 'YYYY-MM-DD HH:mm') }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="viewItems.length" style="margin-top: 16px">
        <h4 style="margin-bottom: 8px; color: #1e293b; font-size: 14px;">费用明细</h4>
        <el-table :data="viewItems" size="small" style="width: 100%">
          <el-table-column prop="costTypeName" label="费用类型" width="120" />
          <el-table-column prop="amount" label="金额" width="120" align="right">
            <template #default="{ row }"><span class="money">¥{{ row.amount }}</span></template>
          </el-table-column>
          <el-table-column label="发票" min-width="200">
            <template #default="{ row }">
              <img v-if="row.invoiceFileUrl" :src="'/api/expense-core-service/invoice/preview/' + row.invoiceFileUrl"
                style="max-width: 180px; max-height: 120px; cursor: pointer; border-radius: 4px" />
              <span v-else class="text-muted">无</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="viewDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CircleCheck, CircleClose, Bell, Finished, Document, Position,
  Search, Refresh, RefreshLeft, Check, Close
} from '@element-plus/icons-vue'
import { getPendingAuditList, getAuditedList, auditBill } from '@/api/audit'
import { getExpenseBillById } from '@/api/expense'
import { formatDateTime } from '@/utils'
import { useMonthClosingStore } from '@/store/monthClosing'
import { useUserStore } from '@/store/user'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const route = useRoute()
const bizType = computed(() => route.meta.bizType)
const userStore = useUserStore()
const closingStore = useMonthClosingStore()
const closingCache = computed(() => closingStore.cache)
const currentTenantId = computed(() => userStore.tenantId ?? 1)

const activeTab = ref('pending')
const loading = ref(false), auditedLoading = ref(false), submitLoading = ref(false)
const auditDialogVisible = ref(false), viewDialogVisible = ref(false), auditDialogTitle = ref('同意')
const tableData = ref([]), auditedData = ref([]), selectedRows = ref([]), currentRow = ref({}), viewData = ref({}), viewItems = ref([])
let isMounted = true

const searchForm = reactive({ empName: '', billNo: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const auditedPagination = reactive({ page: 1, size: 10, total: 0 })
const auditForm = reactive({ auditOpinion: '' })

const pendingCount = computed(() => pagination.total)
const approvedCount = computed(() => auditedData.value.filter(r => r.auditResult === 1).length)
const rejectedCount = computed(() => auditedData.value.filter(r => r.auditResult === 2).length)

async function decorateClosedRows(rows) {
  if (!rows || !rows.length) return
  for (const row of rows) {
    if (row.bizType === 1 && row.billId && !row.closeMonth) {
      try {
        const res = await getExpenseBillById(row.billId)
        row.closeMonth = res?.data?.closeMonth || null
      } catch { row.closeMonth = null }
    }
    if (row.closeMonth) {
      row._closed = Boolean(closingCache.value[`${currentTenantId.value}:${row.closeMonth}`])
      await closingStore.check(row.closeMonth, currentTenantId.value)
      row._closed = Boolean(closingCache.value[`${currentTenantId.value}:${row.closeMonth}`])
    } else {
      row._closed = false
    }
  }
}

watch(closingCache, () => {
  const all = [...tableData.value, ...auditedData.value]
  for (const row of all) {
    if (row.closeMonth) row._closed = Boolean(closingCache.value[`${currentTenantId.value}:${row.closeMonth}`])
  }
})

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPendingAuditList({ ...searchForm, bizType: bizType.value, page: pagination.page, size: pagination.size })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
      await nextTick()
      decorateClosedRows(tableData.value)
    }
  } catch { if (isMounted) tableData.value = [] } finally { if (isMounted) loading.value = false }
}
const loadAuditedData = async () => {
  auditedLoading.value = true
  try {
    const res = await getAuditedList({ bizType: bizType.value, page: auditedPagination.page, size: auditedPagination.size })
    if (isMounted) {
      auditedData.value = Array.isArray(res.data) ? res.data : []
      auditedPagination.total = res.total || 0
      auditedPagination.page = res.current || 1
      auditedPagination.size = res.size || 10
      await nextTick()
      decorateClosedRows(auditedData.value)
    }
  } catch { if (isMounted) auditedData.value = [] } finally { if (isMounted) auditedLoading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { Object.assign(searchForm, { empName: '', billNo: '' }); loadData() }
const handleRefresh = () => { loadData(); if (activeTab.value === 'audited') loadAuditedData() }
const handleSelectionChange = (rows) => { selectedRows.value = rows }

const handleView = async (row) => {
  viewData.value = row; viewItems.value = []; viewDialogVisible.value = true
  if (row.bizType === 1 && row.billId) {
    try { const res = await getExpenseBillById(row.billId); if (res.data?.items) viewItems.value = res.data.items } catch {}
  }
}
const handleApprove = (row) => { auditDialogTitle.value = '同意'; currentRow.value = row; auditForm.auditOpinion = ''; auditDialogVisible.value = true }
const handleReject = (row) => { auditDialogTitle.value = '驳回'; currentRow.value = row; auditForm.auditOpinion = ''; auditDialogVisible.value = true }

const handleAuditSubmit = async () => {
  if (auditDialogTitle.value === '驳回' && !auditForm.auditOpinion) { ElMessage.warning('请输入驳回原因'); return }
  try {
    submitLoading.value = true
    await auditBill({ billId: currentRow.value.id, result: auditDialogTitle.value === '同意' ? 1 : 2, comment: auditForm.auditOpinion })
    if (isMounted) { ElMessage.success('审批成功'); auditDialogVisible.value = false; loadData() }
  } catch {} finally { submitLoading.value = false }
}

const handleBatchApprove = async () => {
  if (selectedRows.value.length === 0) return
  try {
    await ElMessageBox.confirm(`确定要同意选中的 ${selectedRows.value.length} 条单据吗？`, '批量审批', { type: 'warning' })
    for (const row of selectedRows.value) await auditBill({ billId: row.id, result: 1, comment: '批量同意' })
    if (isMounted) { ElMessage.success('批量审批成功'); selectedRows.value = []; loadData() }
  } catch {}
}
const handleBatchReject = async () => {
  if (selectedRows.value.length === 0) return
  try {
    await ElMessageBox.confirm(`确定要驳回选中的 ${selectedRows.value.length} 条单据吗？`, '批量审批', { type: 'warning' })
    for (const row of selectedRows.value) await auditBill({ billId: row.id, result: 2, comment: '批量驳回' })
    if (isMounted) { ElMessage.success('批量审批成功'); selectedRows.value = []; loadData() }
  } catch {}
}

watch(activeTab, (tab) => { if (tab === 'pending') loadData(); else loadAuditedData() })
watch(bizType, () => { activeTab.value = 'pending'; loadData(); loadAuditedData() })
onMounted(() => { loadData(); loadAuditedData() })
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
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-success { background: rgba(16, 185, 129, 0.1); color: $brand-success; }
    &.icon-warning { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
    &.icon-danger { background: rgba(239, 68, 68, 0.1); color: $brand-danger; }
  }
  .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }
}

.audit-tabs {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 4px 24px 24px;

  :deep(.el-tabs__nav-wrap::after) { background: $gray-100; }
  :deep(.el-tabs__item) {
    font-size: 14px; font-weight: 500;
    color: $gray-600;
    &.is-active { color: $brand-primary; }
  }
  :deep(.el-tabs__active-bar) { background-color: $brand-primary; }
}

.tab-label {
  display: flex; align-items: center; gap: 6px;
  .el-icon { font-size: 14px; }
  .tab-badge {
    background: $brand-danger; color: #fff;
    font-size: 11px; font-weight: 500;
    padding: 0 6px; border-radius: 8px;
    min-width: 16px; text-align: center;
  }
}

.selection-tip {
  font-size: 13px; color: $brand-primary; font-weight: 500;
  background: rgba(91, 107, 245, 0.08);
  padding: 4px 10px; border-radius: 4px;
}

.biz-type {
  display: inline-flex; align-items: center; gap: 4px;
  padding: 2px 10px; border-radius: 4px;
  font-size: 12px; font-weight: 500;
  .el-icon { flex-shrink: 0; }
  &.biz-bill {
    background: rgba(91, 107, 245, 0.1); color: $brand-primary;
  }
  &.biz-travel {
    background: rgba(16, 185, 129, 0.1); color: $brand-success;
  }
  .el-icon { font-size: 12px; }
}

.link-text {
  color: $gray-900; font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}
.text-muted { color: $gray-400; }
.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; }
  }
}
.summary-bar {
  @media (max-width: 767px) {
    gap: 12px; padding: 12px 14px;
    .summary-divider { display: none; }
    .summary-item { flex: 1 1 calc(50% - 12px); min-width: 110px; }
    .summary-icon { width: 32px; height: 32px; font-size: 16px; }
    .summary-value { font-size: 16px; }
  }
}
</style>
