<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Tools /></el-icon>
        </div>
        <div>
          <div class="page-header__title">系统参数</div>
          <div class="page-header__desc">维护全局基础参数（关账、审批、限流）</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleEdit">
          <el-icon><Edit /></el-icon><span>修改配置</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="参数名称">
          <el-input v-model="searchForm.paramName" placeholder="请输入参数名称" clearable style="width: 220px" @keyup.enter="handleSearch" />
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
          全局参数列表
          <span class="list-meta">共 {{ tableData.length }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column prop="paramKey" label="参数键名" min-width="200">
          <template #default="{ row }">
            <span class="link-text">{{ row.paramKey }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="paramName" label="参数名称" min-width="180" />
        <el-table-column prop="paramValue" label="参数值" min-width="180" align="center">
          <template #default="{ row }">
            <span class="param-value">
              <el-icon><Setting /></el-icon>
              {{ row.paramValue }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="参数说明" min-width="260" show-overflow-tooltip />
        <el-table-column prop="updateTime" label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.updateTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div style="display: flex; flex-direction: column; gap: 2px; min-width: 0;">
            <span class="param-name">{{ row.paramName }}</span>
            <span class="link-text" style="font-size: 12px;">{{ row.paramKey }}</span>
          </div>
          <span class="param-value">
            <el-icon><Setting /></el-icon>
            {{ row.paramValue }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">参数说明</span>
            <span class="responsive-card__value">{{ row.description || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">更新时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.updateTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <el-dialog v-model="dialogVisible" title="修改全局参数" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="140px">
        <el-form-item label="月度报销截止日">
          <el-input-number v-model="form.closeDay" :min="1" :max="28" />
          <span class="form-tip">（号），每月此日期前须完成报销</span>
        </el-form-item>
        <el-form-item label="审批有效天数">
          <el-input-number v-model="form.auditDay" :min="1" :max="30" />
          <span class="form-tip">（天），超期自动作废</span>
        </el-form-item>
        <el-form-item label="接口限流QPS">
          <el-input-number v-model="form.limitQps" :min="100" :max="10000" :step="100" />
          <span class="form-tip">，网关全局限流阈值</span>
        </el-form-item>
        <div class="warning-note">
          <el-icon><InfoFilled /></el-icon>
          参数保存后立即对所有租户生效，请谨慎操作
        </div>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSubmit" :loading="submitLoading">保存</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { Tools, Setting, InfoFilled, Search, Refresh, RefreshLeft, Edit } from '@element-plus/icons-vue'
import { getGlobalConfig, updateGlobalConfig } from '@/api/tenant'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const tableData = ref([])
const formRef = ref(null)
let isMounted = true

const searchForm = reactive({ paramName: '' })

const form = reactive({ closeDay: 30, auditDay: 7, limitQps: 200 })
const rules = {}

const tableDataMap = [
  { paramKey: 'close_day', paramName: '月度报销截止日', description: '每月报销截止日期，超过日期不可提交报销' },
  { paramKey: 'audit_day', paramName: '审批有效天数', description: '报销单审批有效时长，超时自动作废' },
  { paramKey: 'limit_qps', paramName: '接口限流QPS', description: '网关全局接口限流阈值，防止高并发攻击' }
]

const loadData = async () => {
  loading.value = true
  try {
    const res = await getGlobalConfig()
    if (isMounted) {
      form.closeDay = res.data?.closeDay || 30
      form.auditDay = res.data?.auditDay || 7
      form.limitQps = res.data?.limitQps || 200
      tableData.value = [
        { ...tableDataMap[0], paramValue: form.closeDay, updateTime: res.data?.updateTime },
        { ...tableDataMap[1], paramValue: form.auditDay, updateTime: res.data?.updateTime },
        { ...tableDataMap[2], paramValue: form.limitQps, updateTime: res.data?.updateTime }
      ]
    }
  } catch {
    if (isMounted) tableData.value = tableDataMap.map(item => ({ ...item, paramValue: '-' }))
  } finally { if (isMounted) loading.value = false }
}

const handleSearch = () => {
  const filtered = tableDataMap.filter(item =>
    item.paramName.includes(searchForm.paramName) || item.paramKey.includes(searchForm.paramName)
  )
  if (isMounted) tableData.value = filtered.map(item => ({ ...item, paramValue: '-' }))
}
const handleReset = () => { searchForm.paramName = ''; loadData() }
const handleEdit = () => { dialogVisible.value = true }
const handleSubmit = async () => {
  try {
    submitLoading.value = true
    await updateGlobalConfig(form)
    if (isMounted) { ElMessage.success('配置更新成功'); dialogVisible.value = false; loadData() }
  } catch {} finally { if (isMounted) submitLoading.value = false }
}

onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.link-text {
  color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}

.param-value {
  display: inline-flex; align-items: center; gap: 4px;
  background: rgba(91, 107, 245, 0.1); color: $brand-primary;
  padding: 2px 10px; border-radius: 4px;
  font-size: 13px; font-weight: 600;
  font-variant-numeric: tabular-nums;
  .el-icon { font-size: 12px; }
}

.param-name { color: $gray-900; font-weight: 600; font-size: 14px; }

.form-tip { margin-left: 8px; color: $gray-500; font-size: 12px; }

.warning-note {
  background: rgba(91, 107, 245, 0.06);
  border: 1px solid rgba(91, 107, 245, 0.2);
  border-radius: 6px;
  padding: 8px 12px;
  display: flex; align-items: center; gap: 6px;
  font-size: 12px; color: $gray-600;
  .el-icon { color: $brand-primary; font-size: 14px; }
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
</style>
