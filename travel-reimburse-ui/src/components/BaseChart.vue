<template>
  <div ref="chartRef" :style="{ width: width, height: height }" class="base-chart"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  option: { type: Object, required: true },
  width: { type: String, default: '100%' },
  height: { type: String, default: '320px' }
})

const chartRef = ref(null)
let chart = null
let resizeObserver = null

const init = () => {
  if (!chartRef.value) return
  chart = echarts.init(chartRef.value)
  chart.setOption(props.option)
}

const handleResize = () => {
  if (chart) chart.resize()
}

onMounted(() => {
  nextTick(init)
  window.addEventListener('resize', handleResize)
  if (typeof ResizeObserver !== 'undefined' && chartRef.value) {
    resizeObserver = new ResizeObserver(handleResize)
    resizeObserver.observe(chartRef.value)
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
  if (chart) {
    chart.dispose()
    chart = null
  }
})

watch(
  () => props.option,
  (newOpt) => {
    if (chart) chart.setOption(newOpt, true)
  },
  { deep: true }
)

defineExpose({ resize: handleResize })
</script>

<style lang="scss" scoped>
.base-chart {
  width: 100%;
}
</style>