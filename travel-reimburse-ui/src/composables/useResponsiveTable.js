import { ref, computed, onMounted, onBeforeUnmount } from 'vue'

// ─────────────────────────────────────────────────────────────
//  表格响应式 composable
//
//  用法（在 .vue 中）：
//  const { isMobile, isTablet, isDesktop, tableSize, windowWidth } = useResponsiveTable()
//  const { cardData } = useResponsiveTableData(tableData, columnsMap)
//
//  columnsMap: { key, label, value? }[]，value 默认取 row[key]
// ─────────────────────────────────────────────────────────────

const BP_XS = 480
const BP_SM = 768
const BP_MD = 992
const BP_LG = 1200

export function useResponsiveTable() {
  const windowWidth = ref(typeof window !== 'undefined' ? window.innerWidth : 1200)

  const update = () => { windowWidth.value = window.innerWidth }

  onMounted(() => window.addEventListener('resize', update, { passive: true }))
  onBeforeUnmount(() => window.removeEventListener('resize', update))

  const isMobile = computed(() => windowWidth.value < BP_SM)        // < 768
  const isTablet = computed(() => windowWidth.value >= BP_SM && windowWidth.value < BP_MD)  // 768~991
  const isDesktop = computed(() => windowWidth.value >= BP_MD)
  const isMidScreen = computed(() => windowWidth.value >= BP_MD && windowWidth.value < BP_LG)

  const tableSize = computed(() => (isMobile.value ? 'small' : 'default'))

  return {
    windowWidth,
    isMobile,
    isTablet,
    isDesktop,
    isMidScreen,
    tableSize
  }
}

// 把行数据转成卡片视图用的对象数组
export function useResponsiveTableData(tableData, columnsMap) {
  return computed(() => {
    return (tableData.value || []).map((row, idx) => ({
      __row: row,
      __index: idx,
      items: columnsMap.map(col => ({
        key: col.key,
        label: col.label,
        value: typeof col.value === 'function' ? col.value(row, idx) : row[col.key],
        type: col.type || 'text',          // 'text' | 'tag' | 'money' | 'status' | 'actions'
        span: col.span || 1,               // 1 = 单列；2 = 跨整行
        raw: col
      }))
    }))
  })
}