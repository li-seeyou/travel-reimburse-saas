<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><DataLine /></el-icon>
        </div>
        <div>
          <div class="page-header__title">付款概览</div>
          <div class="page-header__desc">查看月度付款 KPI、趋势与支付方式分布</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="选择月份"
          @change="loadData" style="width: 160px" />
      </div>
    </div>

    <!-- KPI 卡片 -->
    <div class="kpi-row">
      <div class="kpi-card">
        <div class="kpi-icon icon-primary"><el-icon><Money /></el-icon></div>
        <div>
          <div class="kpi-label">本月付款总额</div>
          <div class="kpi-value">¥{{ formatNumber(kpi?.monthPayAmount) }}</div>
          <div class="kpi-extra">
            <span :class="growthClass(kpi?.monthGrowthRate)">
              <el-icon><CaretTop v-if="(kpi?.monthGrowthRate ?? 0) > 0" /><CaretBottom v-else-if="(kpi?.monthGrowthRate ?? 0) < 0" /></el-icon>
              {{ formatRate(kpi?.monthGrowthRate) }}
            </span>
            <span class="kpi-hint">较上月</span>
          </div>
        </div>
      </div>
      <div class="kpi-card">
        <div class="kpi-icon icon-warning"><el-icon><Clock /></el-icon></div>
        <div>
          <div class="kpi-label">待付款总额</div>
          <div class="kpi-value text-warning">¥{{ formatNumber(kpi?.pendingPayAmount) }}</div>
          <div class="kpi-extra"><span class="kpi-hint">待处理账上资金</span></div>
        </div>
      </div>
      <div class="kpi-card">
        <div class="kpi-icon icon-info"><el-icon><Document /></el-icon></div>
        <div>
          <div class="kpi-label">本月付款笔数</div>
          <div class="kpi-value">{{ kpi?.monthPayCount ?? 0 }}</div>
          <div class="kpi-extra"><span class="kpi-hint">已成功付款</span></div>
        </div>
      </div>
      <div class="kpi-card">
        <div class="kpi-icon icon-danger"><el-icon><WarningFilled /></el-icon></div>
        <div>
          <div class="kpi-label">本月失败笔数</div>
          <div class="kpi-value text-danger">{{ kpi?.monthFailCount ?? 0 }}</div>
          <div class="kpi-extra"><span class="kpi-hint">需重新发起</span></div>
        </div>
      </div>
    </div>

    <!-- 图表区 -->
    <el-row :gutter="18" class="chart-row">
      <el-col :span="12">
        <div class="chart-card">
          <div class="chart-header"><el-icon><DataLine /></el-icon> 最近 12 个月付款趋势</div>
          <div ref="trendChartRef" class="chart-box"></div>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="chart-card">
          <div class="chart-header"><el-icon><Histogram /></el-icon> 本月每日付款分布</div>
          <div ref="dailyChartRef" class="chart-box"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="18" class="chart-row">
      <el-col :span="12">
        <div class="chart-card">
          <div class="chart-header"><el-icon><PieChart /></el-icon> 本月支付状态分布</div>
          <div ref="pieChartRef" class="chart-box"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, watch, nextTick, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { CaretTop, CaretBottom, DataLine, Money, Clock, Document, WarningFilled, Histogram, PieChart } from '@element-plus/icons-vue'
import { getOverview } from '@/api/statistics'

const month = ref(new Date().toISOString().slice(0, 7))
const loading = ref(false)
const kpi = ref({})
const yearlyTrend = ref([])
const dailyDistribution = ref([])
const paymentMethod = ref([])

const trendChartRef = ref(null)
const dailyChartRef = ref(null)
const pieChartRef = ref(null)
let trendChart, dailyChart, pieChart

const loadData = async () => {
  loading.value = true
  try {
    const res = await getOverview({ month: month.value })
    if (res.code === 200) {
      kpi.value = res.data.kpiCards || {}
      yearlyTrend.value = res.data.yearlyTrend || []
      dailyDistribution.value = res.data.dailyDistribution || []
      paymentMethod.value = res.data.paymentMethodDistribution || []
      await nextTick()
      renderCharts()
    }
  } finally { loading.value = false }
}

const renderCharts = () => {
  if (trendChartRef.value) {
    trendChart = trendChart || echarts.init(trendChartRef.value)
    trendChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['付款金额', '付款笔数'], top: 0 },
      grid: { left: 60, right: 60, top: 40, bottom: 30 },
      xAxis: { type: 'category', data: yearlyTrend.value.map(i => i.month) },
      yAxis: [
        { type: 'value', name: '金额', axisLabel: { formatter: '{value} ¥' } },
        { type: 'value', name: '笔数', position: 'right' }
      ],
      series: [
        { name: '付款金额', type: 'line', smooth: true, yAxisIndex: 0, data: yearlyTrend.value.map(i => Number(i.amount)), areaStyle: { opacity: 0.2 }, itemStyle: { color: '#5b6bf5' } },
        { name: '付款笔数', type: 'bar', yAxisIndex: 1, data: yearlyTrend.value.map(i => i.count), itemStyle: { color: '#10b981' } }
      ]
    })
  }
  if (dailyChartRef.value) {
    dailyChart = dailyChart || echarts.init(dailyChartRef.value)
    dailyChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 60, right: 30, top: 20, bottom: 30 },
      xAxis: { type: 'category', data: dailyDistribution.value.map(i => i.day.slice(5)) },
      yAxis: { type: 'value', axisLabel: { formatter: '{value} ¥' } },
      series: [{ type: 'bar', data: dailyDistribution.value.map(i => Number(i.amount)), itemStyle: { color: '#5b6bf5' }, barMaxWidth: 18 }]
    })
  }
  if (pieChartRef.value) {
    pieChart = pieChart || echarts.init(pieChartRef.value)
    pieChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
      legend: { bottom: 0 },
      series: [{ type: 'pie', radius: ['40%', '70%'], data: paymentMethod.value.map(i => ({ name: i.name, value: Number(i.value) })) }]
    }, { notMerge: true })  // notMerge: true 避免重影
  }
}

const formatNumber = (v) => {
  if (v === null || v === undefined) return '0.00'
  return Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
const formatRate = (v) => { if (v === null || v === undefined) return '—'; return `${Number(v).toFixed(1)}%` }
const growthClass = (v) => { if (v === null || v === undefined) return 'kpi-extra-neutral'; return Number(v) >= 0 ? 'kpi-extra-up' : 'kpi-extra-down' }

const handleResize = () => { trendChart?.resize(); dailyChart?.resize(); pieChart?.resize() }
watch(month, () => loadData())
onMounted(() => { loadData(); window.addEventListener('resize', handleResize) })
onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose(); dailyChart?.dispose(); pieChart?.dispose()
})
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.kpi-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 18px; margin-bottom: 18px; }
.kpi-card {
  background: #fff; padding: 20px 24px;
  border-radius: $radius-md; box-shadow: $shadow-card;
  display: flex; align-items: center; gap: 14px;
  transition: all 0.2s;
  &:hover { box-shadow: $shadow-card-hover; transform: translateY(-1px); }
  .kpi-icon {
    width: 48px; height: 48px; border-radius: 12px;
    display: flex; align-items: center; justify-content: center; font-size: 22px;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-warning { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-danger { background: rgba(239, 68, 68, 0.1); color: $brand-danger; }
  }
  .kpi-label { font-size: 13px; color: $gray-500; }
  .kpi-value { font-size: 24px; font-weight: 700; color: $gray-900; margin: 4px 0; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .kpi-extra { font-size: 12px; display: flex; align-items: center; gap: 4px; }
  .kpi-extra-up { color: $brand-danger; }
  .kpi-extra-down { color: $brand-success; }
  .kpi-extra-neutral { color: $gray-500; }
  .kpi-hint { color: $gray-400; }
  .text-warning { color: $brand-warning; }
  .text-danger { color: $brand-danger; }
}

.chart-row { margin-bottom: 18px; }
.chart-card {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 18px 20px;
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
</style>
