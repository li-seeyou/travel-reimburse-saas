<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><Promotion /></el-icon></div>
        <div>
          <div class="page-header__title">出差申请详情</div>
          <div class="page-header__desc">查看出差申请基本信息及操作时间线（仅供查阅）</div>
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
      您正在以<strong>企业管理员</strong>身份查看，仅供查阅，不可修改或审批
    </div>

    <div v-loading="loading" class="detail-wrapper">
      <!-- 基本信息 -->
      <div class="detail-card">
        <div class="card-title">
          <div class="card-title__left">
            <span class="card-title__bar"></span>
            <span>申请信息</span>
          </div>
          <span v-if="travel.status !== undefined" class="status-tag" :class="travelStatusClass(travel.status)">
            <span class="status-dot" />
            {{ statusLabel(travel.status) }}
          </span>
        </div>
        <el-descriptions :column="3" border class="info-descriptions">
          <el-descriptions-item label="申请编号">
            <span class="link-text">TRV-{{ travel.id || '-' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="申请人">
            <div class="cell-with-icon">
              <el-icon><User /></el-icon>
              <span>{{ travel.empName || '-' }}</span>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="所在部门">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ travel.deptName || '-' }}</span>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="出差地点">
            <div class="cell-with-icon">
              <el-icon><Location /></el-icon>
              <span>{{ travel.travelAddr || '-' }}</span>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="出差时间" :span="2">
            <span v-if="travel.travelStart && travel.travelEnd" class="time-range">
              <el-icon><Calendar /></el-icon>
              <span>{{ travel.travelStart }} ~ {{ travel.travelEnd }}</span>
              <span class="day-pill">{{ travelDays }} 天</span>
            </span>
            <span v-else class="text-muted">-</span>
          </el-descriptions-item>
          <el-descriptions-item label="预估费用" :span="3">
            <span class="money">¥{{ Number(travel.estimateAmount || 0).toLocaleString() }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="事由" :span="3">
            <span v-if="travel.travelReason">{{ travel.travelReason }}</span>
            <span v-else class="text-muted">-</span>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间" :span="3">
            <span class="link-text">{{ formatDateTime(travel.createTime, 'YYYY-MM-DD HH:mm:ss') }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 操作时间线 -->
      <OperationTimeline :nodes="timeline" class="detail-card" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Promotion, ArrowLeft, View, User, OfficeBuilding, Location, Calendar } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getEnterpriseTravelById, getTravelOperationTimeline } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import OperationTimeline from '@/components/OperationTimeline.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
let isMounted = true

const travel = ref({})
const timeline = ref([])

const statusOptions = [
  { value: 0, label: '草稿' },
  { value: 1, label: '审批中' },
  { value: 2, label: '已通过' },
  { value: 3, label: '已驳回' }
]
const statusLabel = (s) => statusOptions.find(o => o.value === Number(s))?.label || '-'
const travelStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'
  if (s === 1) return 'status-processing'
  if (s === 2) return 'status-approved'
  if (s === 3) return 'status-rejected'
  return 'status-pending'
}

const travelDays = computed(() => {
  if (!travel.value.travelStart || !travel.value.travelEnd) return 0
  const a = new Date(travel.value.travelStart)
  const b = new Date(travel.value.travelEnd)
  if (isNaN(a.getTime()) || isNaN(b.getTime())) return 0
  const days = Math.round((b - a) / (24 * 3600 * 1000)) + 1
  return days > 0 ? days : 1
})

const loadData = async () => {
  const id = route.query.id
  if (!id) { ElMessage.warning('缺少单据 id'); router.back(); return }
  loading.value = true
  try {
    const [detailRes, timelineRes] = await Promise.all([
      getEnterpriseTravelById(id),
      getTravelOperationTimeline(id)
    ])
    if (!isMounted) return
    travel.value = detailRes?.data || {}
    timeline.value = Array.isArray(timelineRes?.data) ? timelineRes.data : []
  } catch (e) {
    if (isMounted) {
      ElMessage.error('加载出差详情失败：' + (e?.message || ''))
      travel.value = {}
      timeline.value = []
    }
  } finally {
    if (isMounted) loading.value = false
  }
}

const goBack = () => router.push('/enterprise-view/travel')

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

.time-range {
  display: inline-flex; align-items: center; gap: 8px;
  color: $gray-700;
  .el-icon { color: $brand-primary; font-size: 13px; }
}
.day-pill {
  display: inline-flex; align-items: center;
  background: rgba(91, 107, 245, 0.1);
  color: $brand-primary;
  padding: 2px 10px;
  border-radius: 4px;
  font-size: 12px; font-weight: 600;
}

.status-tag {
  display: inline-flex; align-items: center;
  padding: 2px 10px; font-size: 12px; font-weight: 500;
  border-radius: 4px; line-height: 1.6;
}
.status-tag.status-pending { color: $gray-500; background: $gray-100; }
.status-tag.status-processing { color: $brand-primary; background: rgba(91, 107, 245, 0.1); }
.status-tag.status-approved { color: $brand-success; background: rgba(16, 185, 129, 0.1); }
.status-tag.status-rejected { color: $brand-danger; background: rgba(239, 68, 68, 0.1); }
.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.page-container {
  @media (max-width: 767px) { padding: 0 !important; }
}
.detail-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px !important;
    .detail-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}
:deep(.el-descriptions) {
  @media (max-width: 991px) { .el-descriptions__label, .el-descriptions__content { padding: 10px 12px; } }
  @media (max-width: 767px) {
    .el-descriptions__label { width: 35% !important; min-width: 100px; }
  }
}
:deep(.el-timeline) {
  @media (max-width: 767px) {
    .el-timeline-item__node { left: 8px !important; }
    .el-timeline-item__wrapper { padding-left: 24px !important; }
  }
}
</style>
