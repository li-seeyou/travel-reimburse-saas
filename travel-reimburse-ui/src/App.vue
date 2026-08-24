<template>
  <router-view />
</template>

<script setup>
</script>

<style lang="scss">
// 全局 box-sizing — 与 styles/index.scss 中 body 规则配合
// 不做 * { margin: 0; padding: 0 } reset，避免破坏 Element Plus 内部组件
*, *::before, *::after {
  box-sizing: border-box;
}

html, body, #app {
  height: 100%;
  width: 100%;
  font-family: 'Microsoft YaHei', -apple-system, BlinkMacSystemFont, sans-serif;
}

// 防止 iOS Safari 橡皮筋溢出
html {
  -webkit-text-size-adjust: 100%;
  -webkit-overflow-scrolling: touch;
}
</style>
