<template>
  <div class="responsive-table">
    <!-- 桌面/平板：表格视图 -->
    <div v-if="!isMobile" class="responsive-table__desktop">
      <el-table
        :data="data"
        v-loading="loading"
        v-bind="$attrs"
        :size="tableSize"
        style="width: 100%"
        @selection-change="handleSelection"
      >
        <slot name="columns" />
      </el-table>
    </div>

    <!-- 移动端：卡片视图 -->
    <div v-else class="responsive-table__mobile responsive-cards">
      <div v-if="!data || data.length === 0" class="responsive-cards__empty">
        <el-icon><DocumentRemove /></el-icon>
        <span>{{ loading ? '加载中...' : '暂无数据' }}</span>
      </div>
      <div
        v-for="(row, idx) in data"
        :key="row.id || row.billNo || idx"
        class="responsive-card"
        @click="handleCardClick(row, idx)"
      >
        <div class="responsive-card__header">
          <slot name="card-header" :row="row" :index="idx" />
        </div>
        <div class="responsive-card__body">
          <slot name="card-body" :row="row" :index="idx" />
        </div>
        <div v-if="$slots['card-actions']" class="responsive-card__actions" @click.stop>
          <slot name="card-actions" :row="row" :index="idx" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useResponsiveTable } from '@/composables/useResponsiveTable'

defineOptions({ inheritAttrs: false })

const props = defineProps({
  data: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['card-click', 'selection-change'])

const { isMobile, tableSize } = useResponsiveTable()

const handleCardClick = (row, idx) => {
  emit('card-click', row, idx)
}

// 移动端无 selection 概念，但兼容父组件监听
const handleSelection = (rows) => {
  emit('selection-change', rows)
}
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.responsive-table {
  width: 100%;
}

.responsive-cards__empty {
  background: #fff;
  border-radius: $radius-md;
  padding: 40px 20px;
  text-align: center;
  color: $gray-400;
  font-size: 13px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;

  .el-icon { font-size: 32px; color: $gray-300; }
}

// 触屏时阴影反馈
.responsive-card:active { transform: scale(0.995); }
</style>
