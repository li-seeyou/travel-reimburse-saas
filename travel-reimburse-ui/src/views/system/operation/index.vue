<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Operation /></el-icon>
        </div>
        <div>
          <div class="page-header__title">运维中心</div>
          <div class="page-header__desc">网关限流、消息队列、定时任务与缓存的统一管理</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadAll">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <el-row :gutter="18">
      <el-col :span="12">
        <div class="panel">
          <div class="panel-header">
            <div class="panel-title">
              <el-icon><Histogram /></el-icon> 网关限流配置
            </div>
            <el-button type="primary" size="small" @click="handleUpdateGateway">
              <el-icon><Check /></el-icon><span>保存配置</span>
            </el-button>
          </div>
          <el-form :model="gatewayConfig" label-width="120px">
            <el-form-item label="全局限流QPS">
              <el-input-number v-model="gatewayConfig.globalQps" :min="100" :max="10000" style="width: 100%" />
            </el-form-item>
            <el-form-item label="用户限流QPS">
              <el-input-number v-model="gatewayConfig.userQps" :min="10" :max="1000" style="width: 100%" />
            </el-form-item>
            <el-form-item label="熔断错误率">
              <el-input-number v-model="gatewayConfig.circuitBreakerRate" :min="50" :max="100" :precision="0" style="width: 100%" />
              <span class="form-tip">%</span>
            </el-form-item>
          </el-form>
        </div>
      </el-col>

      <el-col :span="12">
        <div class="panel">
          <div class="panel-header">
            <div class="panel-title">
              <el-icon><Message /></el-icon> 消息队列状态
            </div>
            <el-button type="success" size="small" @click="handleClearDeadLetter">
              <el-icon><Delete /></el-icon><span>清空死信</span>
            </el-button>
          </div>
          <ResponsiveTable :data="mqStats" size="small">
            <template #columns>
            <el-table-column prop="queueName" label="队列名称" min-width="160" />
            <el-table-column prop="pendingCount" label="待消费" width="90" align="center">
              <template #default="{ row }">
                <span class="stat-num">{{ row.pendingCount }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="consumerCount" label="消费者" width="90" align="center">
              <template #default="{ row }">
                <span class="stat-num">{{ row.consumerCount }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <span class="status-tag" :class="row.status === '正常' ? 'status-approved' : 'status-rejected'">
                  <span class="status-dot" />
                  {{ row.status }}
                </span>
              </template>
            </el-table-column>
            </template>

            <template #card-header="{ row }">
              <span class="responsive-card__value" style="font-weight: 600; color: var(--gray-900);">{{ row.queueName }}</span>
              <span class="status-tag" :class="row.status === '正常' ? 'status-approved' : 'status-rejected'">
                <span class="status-dot" />
                {{ row.status }}
              </span>
            </template>

            <template #card-body="{ row }">
              <div class="responsive-card__row">
                <span class="responsive-card__label">待消费</span>
                <span class="responsive-card__value stat-num">{{ row.pendingCount }}</span>
              </div>
              <div class="responsive-card__row">
                <span class="responsive-card__label">消费者</span>
                <span class="responsive-card__value stat-num">{{ row.consumerCount }}</span>
              </div>
            </template>
          </ResponsiveTable>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="18" style="margin-top: 18px;">
      <el-col :span="12">
        <div class="panel">
          <div class="panel-header">
            <div class="panel-title">
              <el-icon><Timer /></el-icon> 定时任务管理
            </div>
          </div>
          <ResponsiveTable :data="jobs" size="small">
            <template #columns>
            <el-table-column prop="jobName" label="任务名称" min-width="160" />
            <el-table-column prop="cron" label="Cron表达式" width="120" align="center">
              <template #default="{ row }"><span class="cron-text">{{ row.cron }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.status" @change="handleToggleJob(row)" />
              </template>
            </el-table-column>
            <el-table-column prop="lastRunTime" label="上次执行" width="170">
              <template #default="{ row }">{{ formatDateTime(row.lastRunTime, 'YYYY-MM-DD HH:mm') }}</template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link size="small" @click="handleRunJob(row)">执行</el-button>
              </template>
            </el-table-column>
            </template>

            <template #card-header="{ row }">
              <div style="display: flex; flex-direction: column; gap: 4px; min-width: 0;">
                <span style="font-weight: 600; color: var(--gray-900); font-size: 14px;">{{ row.jobName }}</span>
                <span class="cron-text">{{ row.cron }}</span>
              </div>
              <el-switch v-model="row.status" @change="handleToggleJob(row)" />
            </template>

            <template #card-body="{ row }">
              <div class="responsive-card__row responsive-card__full">
                <span class="responsive-card__label">上次执行</span>
                <span class="responsive-card__value">{{ formatDateTime(row.lastRunTime, 'YYYY-MM-DD HH:mm') }}</span>
              </div>
            </template>

            <template #card-actions="{ row }">
              <el-button type="primary" size="small" link @click="handleRunJob(row)">执行</el-button>
            </template>
          </ResponsiveTable>
        </div>
      </el-col>

      <el-col :span="12">
        <div class="panel">
          <div class="panel-header">
            <div class="panel-title">
              <el-icon><Coin /></el-icon> 缓存管理
            </div>
            <el-button type="warning" size="small" @click="handleClearCache">
              <el-icon><Delete /></el-icon><span>清理过期</span>
            </el-button>
          </div>
          <div class="cache-stats">
            <div class="cache-item">
              <div class="cache-label">键总数</div>
              <div class="cache-value">{{ cacheStats.totalKeys }}</div>
            </div>
            <div class="cache-item">
              <div class="cache-label">发票查重</div>
              <div class="cache-value">{{ cacheStats.invoiceCache }}</div>
            </div>
            <div class="cache-item">
              <div class="cache-label">预算缓存</div>
              <div class="cache-value">{{ cacheStats.budgetCache }}</div>
            </div>
            <div class="cache-item">
              <div class="cache-label">登录缓存</div>
              <div class="cache-value">{{ cacheStats.loginCache }}</div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="panel" style="margin-top: 18px;">
      <div class="panel-header">
        <div class="panel-title">
          <el-icon><Document /></el-icon> 运维操作日志
        </div>
        <el-button type="primary" size="small" @click="handleRefreshLogs">
          <el-icon><Refresh /></el-icon><span>刷新日志</span>
        </el-button>
      </div>
      <ResponsiveTable :data="logs" :loading="loading">
        <template #columns>
        <el-table-column prop="operator" label="操作人" min-width="120" />
        <el-table-column prop="action" label="操作类型" min-width="160" />
        <el-table-column prop="target" label="操作对象" min-width="220" show-overflow-tooltip />
        <el-table-column label="结果" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.result === '成功' ? 'status-approved' : 'status-rejected'">
              <span class="status-dot" />
              {{ row.result }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP地址" min-width="140">
          <template #default="{ row }"><span class="link-text">{{ row.ip }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="操作时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div style="display: flex; flex-direction: column; gap: 2px; min-width: 0;">
            <span style="font-weight: 600; color: var(--gray-900);">{{ row.operator }}</span>
            <span style="font-size: 12px; color: var(--gray-500);">{{ row.action }}</span>
          </div>
          <span class="status-tag" :class="row.result === '成功' ? 'status-approved' : 'status-rejected'">
            <span class="status-dot" />
            {{ row.result }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">操作对象</span>
            <span class="responsive-card__value">{{ row.target || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">IP 地址</span>
            <span class="responsive-card__value link-text">{{ row.ip || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">操作时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>
      </ResponsiveTable>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Operation, Histogram, Message, Timer, Coin, Document,
  Check, Delete, Refresh
} from '@element-plus/icons-vue'
import {
  getGatewayConfig, updateGatewayConfig, getMqStats, clearDeadLetter,
  getJobs, toggleJob, runJob, getCacheStats, clearCache,
  getOperationLogs, refreshLogs
} from '@/api/operation'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const gatewayConfig = reactive({ globalQps: 1000, userQps: 100, circuitBreakerRate: 70 })
const mqStats = ref([])
const jobs = ref([])
const cacheStats = reactive({ totalKeys: 0, invoiceCache: 0, budgetCache: 0, loginCache: 0 })
const logs = ref([])
let isMounted = true

const loadGateway = async () => { try { if (isMounted) Object.assign(gatewayConfig, (await getGatewayConfig()).data) } catch {} }
const loadMq = async () => { try { if (isMounted) mqStats.value = (await getMqStats()).data || [] } catch { if (isMounted) mqStats.value = [] } }
const loadJobs = async () => { try { if (isMounted) jobs.value = (await getJobs()).data || [] } catch { if (isMounted) jobs.value = [] } }
const loadCache = async () => { try { if (isMounted) Object.assign(cacheStats, (await getCacheStats()).data) } catch {} }
const loadLogs = async () => { try { if (isMounted) logs.value = (await getOperationLogs()).data || [] } catch { if (isMounted) logs.value = [] } }

const loadAll = async () => {
  if (!isMounted) return
  loading.value = true
  await Promise.all([loadGateway(), loadMq(), loadJobs(), loadCache(), loadLogs()])
  if (isMounted) loading.value = false
}

const handleUpdateGateway = async () => {
  try { await updateGatewayConfig(gatewayConfig); if (isMounted) ElMessage.success('网关配置已更新') } catch {}
}
const handleClearDeadLetter = async () => {
  try { await clearDeadLetter(); if (isMounted) ElMessage.success('死信队列已清空'); await loadMq() } catch {}
}
const handleToggleJob = async (job) => {
  try { await toggleJob(job.jobKey, job.status); if (isMounted) ElMessage.success(`定时任务"${job.jobName}"已${job.status ? '启用' : '停用'}`) } catch {}
}
const handleRunJob = async (job) => {
  try { await runJob(job.jobKey); if (isMounted) ElMessage.success(`任务"${job.jobName}"已触发执行`); await loadJobs() } catch {}
}
const handleClearCache = async () => {
  try { await clearCache(); if (isMounted) ElMessage.success('过期缓存已清理'); await loadCache() } catch {}
}
const handleRefreshLogs = async () => {
  try { await refreshLogs(); await loadLogs(); if (isMounted) ElMessage.success('日志已刷新') } catch {}
}
onMounted(() => loadAll())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.panel {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 20px 24px;
  margin-bottom: 0;

  @media (max-width: 767px) { padding: 16px 16px; border-radius: $radius-sm; }
}
.panel-header {
  display: flex; justify-content: space-between; align-items: center;
  margin-bottom: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid $gray-100;
}
.panel-title {
  font-size: 15px; font-weight: 600; color: $gray-900;
  display: flex; align-items: center; gap: 8px;
  &::before {
    content: '';
    width: 3px; height: 14px;
    background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
    border-radius: 2px;
  }
  .el-icon { color: $brand-primary; font-size: 16px; }
}

.form-tip { margin-left: 8px; color: $gray-500; font-size: 12px; }

.stat-num {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-weight: 600; color: $gray-900;
  font-variant-numeric: tabular-nums;
}
.cron-text {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 12px; color: $gray-700;
  background: $gray-50; padding: 2px 8px; border-radius: 4px;
}

.cache-stats { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
.cache-item {
  display: flex; flex-direction: column; gap: 6px;
  padding: 14px 18px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.04) 0%, rgba(124, 58, 237, 0.04) 100%);
  border: 1px solid $gray-100;
  border-radius: 8px;
  transition: all 0.18s;
  &:hover { box-shadow: $shadow-card-hover; transform: translateY(-1px); }
  .cache-label { font-size: 12px; color: $gray-500; }
  .cache-value {
    font-size: 22px; font-weight: 700;
    color: $brand-primary;
    font-variant-numeric: tabular-nums;
  }
}

.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}
.link-text {
  color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}

// 响应式
:deep(.el-row) { row-gap: 14px; }
</style>
