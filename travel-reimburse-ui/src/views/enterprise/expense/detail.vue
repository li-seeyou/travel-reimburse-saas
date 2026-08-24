<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><Document /></el-icon></div>
        <div>
          <div class="page-header__title">报销单详情</div>
          <div class="page-header__desc">查看报销单基本信息、费用明细及操作时间线（仅供查阅）</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="goBack">
          <el-icon><ArrowLeft /></el-icon><span>返回列表</span>
        </el-button>
      </div>
    </div>

    <!-- 只读提示 -->
    <div class="warning-note warning-note--info">
      <el-icon><View /></el-icon>
      您正在以<strong>企业管理员</strong>身份查看，仅供查阅，不可修改、审批或付款
    </div>

    <div v-loading="loading" class="detail-wrapper">
      <!-- 基本信息 -->
      <div class="detail-card">
        <div class="card-title">
          <div class="card-title__left">
            <span class="card-title__bar"></span>
            <span>单据信息</span>
          </div>
          <span v-if="bill.status !== undefined" class="status-tag" :class="billStatusClass(bill.status)">
            <span class="status-dot" />
            {{ statusLabel(bill.status) }}
          </span>
        </div>
        <el-descriptions :column="3" border class="info-descriptions">
          <el-descriptions-item label="报销单号">
            <span class="link-text">{{ bill.billNo || '-' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="申请人">
            <div class="cell-with-icon">
              <el-icon><User /></el-icon>
              <span>{{ bill.empName || '-' }}</span>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="所在部门">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ bill.deptName || '-' }}</span>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="报销金额">
            <span class="money">¥{{ Number(bill.totalAmount || 0).toLocaleString() }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="关联出差">
            <span v-if="bill.travelId" class="link-text">TRV-{{ bill.travelId }}</span>
            <span v-else class="text-muted">-</span>
          </el-descriptions-item>
          <el-descriptions-item label="关账月份">
            <span v-if="bill.closeMonth" class="month-cell">
              <el-icon><Calendar /></el-icon>{{ bill.closeMonth }}
            </span>
            <span v-else class="text-muted">-</span>
          </el-descriptions-item>
          <el-descriptions-item label="提交时间" :span="3">
            <span class="link-text">{{ formatDateTime(bill.createTime, 'YYYY-MM-DD HH:mm:ss') }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="备注" :span="3">{{ bill.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 费用明细 -->
      <div v-if="items.length" class="detail-card">
        <div class="card-title">
          <div class="card-title__left">
            <span class="card-title__bar"></span>
            <span>费用明细</span>
            <span class="list-meta">共 {{ items.length }} 条</span>
          </div>
          <span class="money">合计 ¥{{ totalItemAmount.toLocaleString() }}</span>
        </div>
        <el-table :data="items" style="width: 100%">
          <el-table-column type="index" label="#" width="60" align="center">
            <template #default="{ $index }">
              <span class="row-index">{{ $index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="costTypeName" label="费用类型" min-width="140">
            <template #default="{ row }">
              <div class="cell-with-icon">
                <el-icon><Tickets /></el-icon>
                <span>{{ row.costTypeName || '-' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="amount" label="金额" min-width="140" align="right">
            <template #default="{ row }">
              <span class="money">¥{{ Number(row.amount || 0).toLocaleString() }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="row.remark">{{ row.remark }}</span>
              <span v-else class="text-muted">-</span>
            </template>
          </el-table-column>
          <el-table-column label="发票" min-width="180">
            <template #default="{ row }">
              <div v-if="row.invoiceFileUrl" class="invoice-cell">
                <img :src="'/api/expense-core-service/invoice/preview/' + row.invoiceFileUrl"
                  class="invoice-thumb" @click="previewInvoice(row.invoiceFileUrl)" />
                <span class="invoice-link" @click="previewInvoice(row.invoiceFileUrl)">
                  <el-icon><View /></el-icon>查看
                </span>
              </div>
              <span v-else class="text-muted">无</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 操作时间线 -->
      <OperationTimeline :nodes="timeline" class="detail-card" />
    </div>

    <!-- 发票预览 -->
    <el-dialog v-model="previewVisible" title="发票预览" width="640px" :footer="null">
      <div class="invoice-preview">
        <img v-if="previewUrl" :src="previewUrl" style="max-width: 100%; max-height: 70vh; display: block; margin: 0 auto;" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Document, ArrowLeft, View, User, OfficeBuilding, Calendar, Tickets } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getEnterpriseBillById, getBillOperationTimeline } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import OperationTimeline from '@/components/OperationTimeline.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
let isMounted = true

const bill = ref({})
const items = ref([])
const timeline = ref([])

const previewVisible = ref(false)
const previewUrl = ref('')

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
  // 后端真实 status=1 或 2 都展示为"审批中"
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

const totalItemAmount = computed(() =>
  items.value.reduce((sum, it) => sum + Number(it.amount || 0), 0)
)

const loadData = async () => {
  const id = route.query.id
  if (!id) { ElMessage.warning('缺少单据 id'); router.back(); return }
  loading.value = true
  try {
    const [detailRes, timelineRes] = await Promise.all([
      getEnterpriseBillById(id),
      getBillOperationTimeline(id)
    ])
    if (!isMounted) return
    bill.value = detailRes?.data || {}
    items.value = Array.isArray(bill.value.items) ? bill.value.items : []
    timeline.value = Array.isArray(timelineRes?.data) ? timelineRes.data : []
  } catch (e) {
    if (isMounted) {
      ElMessage.error('加载报销单详情失败：' + (e?.message || ''))
      bill.value = {}
      items.value = []
      timeline.value = []
    }
  } finally {
    if (isMounted) loading.value = false
  }
}

const previewInvoice = (fileUrl) => {
  previewUrl.value = '/api/expense-core-service/invoice/preview/' + fileUrl
  previewVisible.value = true
}

const goBack = () => router.push('/enterprise-view/expense')

onMounted(() => { loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.warning-note {
  display: flex; align-items: center; gap: 6px;
  border-radius: $radius-md;
  padding: 12px 18px;
  font-size: 13px;
  margin-bottom: 18px;
  .el-icon { font-size: 14px; }
  strong { font-weight: 600; }

  &--info {
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.06) 0%, rgba(124, 58, 237, 0.06) 100%);
    border: 1px solid rgba(91, 107, 245, 0.2);
    color: $gray-700;
    .el-icon { color: $brand-primary; }
    strong { color: $brand-primary-2; }
  }
}

.detail-wrapper {
  display: flex; flex-direction: column; gap: 16px;
}

.detail-card {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 20px 24px;
}

.card-title {
  display: flex; justify-content: space-between; align-items: center;
  font-size: 15.5px; font-weight: 600; color: $gray-900;
  margin-bottom: 18px; padding-bottom: 14px;
  border-bottom: 1px solid $gray-100;
}
.card-title__left { display: flex; align-items: center; gap: 8px; }
.card-title__bar {
  display: inline-block;
  width: 3px; height: 16px;
  background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
  border-radius: 2px;
}

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; font-weight: 400; }

.info-descriptions {
  :deep(.el-descriptions__label) {
    color: $gray-700; font-weight: 500;
    background: $gray-50 !important;
    width: 110px;
  }
  :deep(.el-descriptions__content) {
    padding: 12px 16px;
  }
}

.cell-with-icon {
  display: inline-flex; align-items: center; gap: 6px;
  color: $gray-700;
  .el-icon { color: $brand-primary; font-size: 13px; }
}
.link-text {
  color: $gray-900; font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}
.text-muted { color: $gray-400; }
.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }

.month-cell {
  display: inline-flex; align-items: center; gap: 4px;
  font-size: 13px; color: $gray-700;
  background: $gray-50; padding: 2px 8px; border-radius: 4px;
  .el-icon { font-size: 12px; color: $gray-400; }
}

.row-index {
  display: inline-flex; align-items: center; justify-content: center;
  width: 24px; height: 24px; border-radius: 50%;
  background: $gray-100; color: $gray-600;
  font-size: 12px; font-weight: 600;
}

.invoice-cell { display: flex; align-items: center; gap: 10px; }
.invoice-thumb {
  max-width: 80px; max-height: 50px; cursor: pointer;
  border-radius: 4px; border: 1px solid $gray-200;
  transition: transform 0.2s;
  &:hover { transform: scale(1.05); box-shadow: $shadow-card-hover; }
}
.invoice-link {
  display: inline-flex; align-items: center; gap: 4px;
  color: $brand-primary; font-size: 12px; cursor: pointer;
  .el-icon { font-size: 12px; }
  &:hover { color: $brand-primary-2; }
}

.status-tag {
  display: inline-flex; align-items: center;
  padding: 2px 10px; font-size: 12px; font-weight: 500;
  border-radius: 4px; line-height: 1.6;
}
.status-tag.status-pending { color: $gray-500; background: $gray-100; }
.status-tag.status-processing { color: $brand-primary; background: rgba(91, 107, 245, 0.1); }
.status-tag.status-approved, .status-tag.status-paid { color: $brand-success; background: rgba(16, 185, 129, 0.1); }
.status-tag.status-rejected { color: $brand-danger; background: rgba(239, 68, 68, 0.1); }
.status-tag.status-cancelled { color: $gray-500; background: $gray-100; }
.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.invoice-preview {
  text-align: center;
  background: $gray-50; padding: 16px; border-radius: $radius-sm;
}

.page-container {
  @media (max-width: 767px) { padding: 0 !important; }
}

.info-descriptions {
  @media (max-width: 991px) { :deep(.el-descriptions__label), :deep(.el-descriptions__content) { padding: 10px 12px; } }
  @media (max-width: 767px) {
    :deep(.el-descriptions__label) { width: 35% !important; min-width: 100px; }
  }
}

// 详情页 header
.detail-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px !important;
    .detail-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

// timeline 节点缩进
:deep(.el-timeline) {
  @media (max-width: 767px) {
    .el-timeline-item__node { left: 8px !important; }
    .el-timeline-item__wrapper { padding-left: 24px !important; }
  }
}
</style>
