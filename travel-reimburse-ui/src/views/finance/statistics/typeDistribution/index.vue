<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><PieChart /></el-icon></div>
        <div>
          <div class="page-header__title">费用类型分布</div>
          <div class="page-header__desc">按月份 / 年份查看费用类型占比与 TOP10 排行</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="选择月份"
          @change="loadData" style="width: 160px" />
        <el-date-picker v-model="year" type="year" value-format="YYYY" placeholder="选择年份"
          @change="loadData" style="width: 120px" />
      </div>
    </div>

    <el-row :gutter="18">
      <el-col :span="12">
        <div class="chart-card">
          <div class="chart-header"><el-icon><PieChart /></el-icon> 本月费用类型占比</div>
          <div ref="pieChartRef" class="chart-box"></div>
          <el-empty v-if="distribution.length === 0 && !loading" description="暂无本月数据" :image-size="80" />
        </div>
      </el-col>
      <el-col :span="12">
        <div class="chart-card">
          <div class="chart-header"><el-icon><Histogram /></el-icon> {{ year }}年各类型 TOP10</div>
          <div ref="barChartRef" class="chart-box"></div>
          <el-empty v-if="top10.length === 0 && !loading" description="暂无年度数据" :image-size="80" />
        </div>
      </el-col>
    </el-row>

    <div class="table-container" style="margin-top: 18px;">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          本月费用类型明细
          <span class="list-meta">共 {{ distribution.length }} 条</span>
        </div>
      </div>
      <el-table :data="distribution" v-loading="loading" style="width: 100%">
        <el-table-column prop="name" label="费用类型" min-width="200">
          <template #default="{ row }">
            <div class="cell-with-icon">
              <span class="type-dot" :style="{ background: ['#5b6bf5','#7c3aed','#06b6d4','#10b981','#f59e0b','#ef4444','#3b82f6'][distribution.indexOf(row) % 7] }"></span>
              <span>{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="金额" min-width="160" align="right">
          <template #default="{ row }"><span class="money">¥{{ formatNumber(row.value) }}</span></template>
        </el-table-column>
        <el-table-column label="占比" min-width="280">
          <template #default="{ row }">
            <div class="usage-cell">
              <el-progress :percentage="getPercent(row.value)" :stroke-width="14" />
              <span class="usage-pct">{{ getPercent(row.value) }}%</span>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="distribution.length === 0 && !loading" description="暂无统计数据" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch, nextTick, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { PieChart, Histogram } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getExpenseType } from '@/api/statistics'

const month = ref(new Date().toISOString().slice(0, 7))
const year = ref(new Date().getFullYear().toString())
const loading = ref(false)
const distribution = ref([])
const top10 = ref([])

const pieChartRef = ref(null)
const barChartRef = ref(null)
let pieChart, barChart

const loadData = async () => {
  loading.value = true
  try {
    const res = await getExpenseType({ month: month.value, year: year.value })
    if (res.code === 200) {
      distribution.value = res.data.expenseTypeDistribution || []
      top10.value = res.data.expenseTypeTop10 || []
      await nextTick()
      renderCharts()
    }
  } catch (e) { ElMessage.error('加载费用类型失败：' + (e.message || '网络异常')) }
  finally { loading.value = false }
}

const renderCharts = () => {
  if (pieChartRef.value) {
    pieChart = pieChart || echarts.init(pieChartRef.value)
    pieChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
      legend: { bottom: 0, type: 'scroll' },
      color: ['#5b6bf5', '#7c3aed', '#06b6d4', '#10b981', '#f59e0b', '#ef4444', '#3b82f6'],
      series: [{
        type: 'pie', radius: ['40%', '70%'],
        data: distribution.value.map(i => ({ name: i.name, value: Number(i.value) }))
      }]
    }, { notMerge: true })  // notMerge: true 避免重影
  }
  if (barChartRef.value) {
    barChart = barChart || echarts.init(barChartRef.value)
    const sorted = [...top10.value].sort((a, b) => Number(a.value) - Number(b.value))
    barChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 100, right: 30, top: 20, bottom: 30 },
      xAxis: { type: 'value', axisLabel: { formatter: '¥{value}' } },
      yAxis: { type: 'category', data: sorted.map(i => i.name) },
      series: [{
        type: 'bar', data: sorted.map(i => Number(i.value)),
        itemStyle: { color: '#5b6bf5', borderRadius: [0, 4, 4, 0] }, barMaxWidth: 22
      }]
    }, { notMerge: true })  // notMerge: true 避免重影
  }
}

const getPercent = (v) => {
  const total = distribution.value.reduce((s, i) => s + Number(i.value || 0), 0)
  if (total === 0) return 0
  return Math.round(Number(v) / total * 1000) / 10
}
const formatNumber = (v) => {
  if (v === null || v === undefined) return '0.00'
  return Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const handleResize = () => { pieChart?.resize(); barChart?.resize() }
watch([month, year], () => loadData())
onMounted(() => { loadData(); window.addEventListener('resize', handleResize) })
onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  pieChart?.dispose(); barChart?.dispose()
})
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.chart-card {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 18px 20px;
  height: 100%;
}
.chart-header {
  font-size: 15px; font-weight: 600; color: $gray-900;
  margin-bottom: 12px; display: flex; align-items: center; gap: 8px;
  padding-bottom: 12px; border-bottom: 1px solid $gray-100;
  &::before {
    content: ''; width: 3px; height: 14px;
    background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
    border-radius: 2px;
  }
  .el-icon { color: $brand-primary; font-size: 16px; }
}
.chart-box { height: 320px; }

.cell-with-icon { display: inline-flex; align-items: center; gap: 8px; color: $gray-700; }
.type-dot {
  width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0;
  box-shadow: 0 0 0 2px rgba(255,255,255,1), 0 0 0 3px rgba(0,0,0,0.05);
}

.usage-cell { display: flex; align-items: center; gap: 12px; }
.usage-pct { font-size: 13px; color: $gray-600; font-weight: 500; min-width: 50px; text-align: right; font-variant-numeric: tabular-nums; }

.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
</style>
