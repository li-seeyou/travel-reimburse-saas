<template>
  <div class="layout-container">
    <el-container>
      <!-- 侧边栏 -->
      <el-aside :width="isCollapse ? '64px' : '220px'" class="sidebar">
        <div class="logo">
          <div class="logo-mark" v-if="!isCollapse">
            <svg width="22" height="22" viewBox="0 0 36 36" fill="none">
              <path d="M18 3L32 10V26L18 33L4 26V10L18 3Z" fill="rgba(255,255,255,0.2)" stroke="rgba(255,255,255,0.7)" stroke-width="1.5"/>
              <path d="M18 10L26 14.5V23.5L18 28L10 23.5V14.5L18 10Z" fill="rgba(255,255,255,0.45)"/>
              <path d="M14 18L18 20.5L22 18L18 15.5L14 18Z" fill="white"/>
            </svg>
          </div>
          <el-icon v-else class="logo-icon-mini">
            <svg width="22" height="22" viewBox="0 0 36 36" fill="none">
              <path d="M18 3L32 10V26L18 33L4 26V10L18 3Z" fill="rgba(91,107,245,0.2)" stroke="rgba(91,107,245,0.85)" stroke-width="1.5"/>
              <path d="M14 18L18 20.5L22 18L18 15.5L14 18Z" fill="#5b6bf5"/>
            </svg>
          </el-icon>
          <span v-if="!isCollapse" class="logo-text">云途智报</span>
        </div>
        <el-menu
          :default-active="activeMenu"
          :collapse="isCollapse"
          :collapse-transition="false"
          :router="true"
          class="sidebar-menu"
        >
          <template v-for="item in menus" :key="item.path">
            <el-sub-menu v-if="item.children && item.children.length" :index="item.path">
              <template #title>
                <el-icon><component :is="item.meta.icon" /></el-icon>
                <span>{{ item.meta.title }}</span>
              </template>
              <template v-for="child in item.children" :key="child.path">
                <el-menu-item
                  v-if="!child.meta?.hidden && (!child.meta?.roles || child.meta.roles.includes(userRole))"
                  :index="child.path"
                >
                  {{ child.meta.title }}
                </el-menu-item>
              </template>
            </el-sub-menu>
            <el-menu-item v-else :index="item.path">
              <el-icon><component :is="item.meta.icon" /></el-icon>
              <span>{{ item.meta.title }}</span>
            </el-menu-item>
          </template>
        </el-menu>
        <!-- 侧边栏底部用户信息 -->
        <div class="sidebar-footer" :class="{ collapsed: isCollapse }">
          <el-dropdown @command="handleCommand" trigger="click" popper-class="user-dropdown">
            <div class="user-card">
              <el-avatar :size="34" :src="userStore.userInfo?.avatar" class="user-avatar">
                {{ userStore.userInfo?.empName?.charAt(0) }}
              </el-avatar>
              <div class="user-details" v-if="!isCollapse">
                <span class="user-name">{{ userStore.userInfo?.empName }}</span>
                <span class="user-role">{{ userStore.userInfo?.roleName }}</span>
              </div>
              <el-icon v-if="!isCollapse" class="dropdown-icon"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon><span>个人中心</span>
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">
                  <el-icon><SwitchButton /></el-icon><span>退出登录</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-aside>

      <el-container>
        <!-- 主内容区 -->
        <el-main class="main-content">
          <router-view :key="route.fullPath" />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { asyncRoutes } from '@/router'
import { ArrowDown, User, SwitchButton } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isCollapse = ref(false)
const activeMenu = computed(() => route.path)
const userRole = computed(() => userStore.userInfo?.roleKey || '')

const menus = computed(() => {
  if (!userRole.value) return []
  return asyncRoutes.filter(item => {
    if (item.meta?.hidden) return false
    if (!item.meta?.roles) return true
    return item.meta.roles.includes(userRole.value)
  })
})

const toggleCollapse = () => {
  isCollapse.value = !isCollapse.value
}

const handleCommand = async (command) => {
  switch (command) {
    case 'profile':
      router.push('/profile')
      break
    case 'logout':
      await userStore.logout()
      router.push('/login')
      break
  }
}

onMounted(() => {
  if (!userStore.userInfo) {
    userStore.getUserInfo()
  }
})
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.layout-container {
  height: 100vh;
  width: 100vw;
}

.sidebar {
  background: #0f172a; // 深石板色，比纯黑更柔和
  transition: width 0.25s ease;
  overflow: visible;       // 不能 hidden，否则下拉菜单会被裁掉
  position: relative;      // 提供堆叠上下文
  z-index: 100;            // 确保比主内容区高
  display: flex;
  flex-direction: column;
  border-right: 1px solid #1e293b;

  .logo {
    height: 60px;
    display: flex;
    align-items: center;
    justify-content: flex-start;
    gap: 10px;
    padding: 0 20px;
    color: #fff;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
    flex-shrink: 0;

    .logo-mark {
      width: 32px;
      height: 32px;
      border-radius: 8px;
      background: linear-gradient(135deg, $brand-primary 0%, $brand-primary-2 100%);
      display: flex;
      align-items: center;
      justify-content: center;
      box-shadow: 0 4px 12px rgba(91, 107, 245, 0.3);
      flex-shrink: 0;
    }
    .logo-icon-mini {
      width: 32px;
      height: 32px;
      border-radius: 8px;
      background: rgba(91, 107, 245, 0.12);
      display: flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
    }
    .logo-text {
      font-size: 16px;
      font-weight: 600;
      letter-spacing: 0.5px;
      color: #f8fafc;
      line-height: 32px;       // 与 logo-mark 同高，保证文字基线居中
      flex: 1;
      min-width: 0;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  .sidebar-menu {
    border-right: none;
    flex: 1;
    overflow-y: auto;
    overflow-x: hidden;       // 横向只裁菜单本身（折叠时），不动外部
    background: transparent !important;

    // 全局覆盖 Element Plus 菜单色
    :deep(.el-menu) {
      background: transparent;
      border-right: none;
    }
    :deep(.el-menu-item),
    :deep(.el-sub-menu__title) {
      color: #94a3b8;
      height: 44px;
      line-height: 44px;
      margin: 2px 8px;
      border-radius: 8px;
      font-size: 13px;
      font-weight: 500;
      transition: all 0.18s;

      .el-icon {
        color: #94a3b8;
        font-size: 16px;
        margin-right: 10px;
        transition: color 0.18s;
      }
      &:hover {
        background: rgba(91, 107, 245, 0.08) !important;
        color: #cbd5e1 !important;
        .el-icon { color: #cbd5e1; }
      }
    }
    :deep(.el-menu-item.is-active) {
      background: linear-gradient(135deg, rgba(91, 107, 245, 0.2), rgba(124, 58, 237, 0.2)) !important;
      color: #fff !important;
      box-shadow: 0 2px 8px rgba(91, 107, 245, 0.18);
      .el-icon { color: #fff; }
    }
    :deep(.el-sub-menu .el-menu-item) {
      margin: 2px 12px 2px 16px;
      font-size: 13px;
      padding-left: 16px !important;
      &.is-active {
        background: rgba(91, 107, 245, 0.15) !important;
        color: #fff !important;
        box-shadow: none;
      }
    }
  }

  .sidebar-footer {
    flex-shrink: 0;
    padding: 12px;
    border-top: 1px solid rgba(255, 255, 255, 0.06);
    position: relative;     // 创建独立堆叠上下文，避免下拉菜单被遮
    z-index: 2000;

    &.collapsed {
      padding: 12px 8px;
      display: flex;
      justify-content: center;
      .user-card { justify-content: center; padding: 0; }
    }

    .user-card {
      display: flex;
      align-items: center;     // 关键：让头像和文字整体居中
      gap: 10px;
      padding: 8px 10px;
      border-radius: 8px;
      cursor: pointer;
      transition: background 0.2s;
      width: 100%;

      &:hover { background: rgba(255, 255, 255, 0.04); }

      .user-avatar {
        flex-shrink: 0;
        background: linear-gradient(135deg, $brand-primary, $brand-primary-2);
        color: #fff;
        font-weight: 600;
      }
      .user-details {
        flex: 1;
        min-width: 0;
        display: flex;
        flex-direction: column;
        justify-content: center;   // 文字内部上下居中
        gap: 3px;
        height: 34px;             // 与头像等高
        .user-name {
          font-size: 13px;
          font-weight: 600;
          color: #f1f5f9;
          line-height: 1.2;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }
        .user-role {
          font-size: 11px;
          color: #94a3b8;
          line-height: 1.2;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }
      }
      .dropdown-icon {
        color: #64748b;
        font-size: 11px;
        flex-shrink: 0;
      }
    }
  }
}

.main-content {
  background: $main-bg;
  padding: 20px 24px;
  overflow-y: auto;
  height: 100vh;
}

// ── 用户下拉菜单 ──
:deep(.user-dropdown) {
  .el-dropdown-menu {
    padding: 6px;
    border-radius: 10px;
    box-shadow: 0 12px 32px rgba(15, 23, 42, 0.16);
    border: 1px solid $gray-100;
    min-width: 160px;
  }
  .el-dropdown-menu__item {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 12px;
    border-radius: 6px;
    font-size: 13px;
    color: $gray-700;
    line-height: 1.4;
    .el-icon { font-size: 14px; color: $gray-500; }
    &:hover {
      background: rgba(91, 107, 245, 0.08) !important;
      color: $brand-primary !important;
      .el-icon { color: $brand-primary; }
    }
    &.is-divided {
      margin-top: 4px;
      border-top: 1px solid $gray-100;
      padding-top: 8px;
    }
  }
}

.fade-enter-active, .fade-leave-active {
  transition: opacity 0.15s ease;
}
.fade-enter-from, .fade-leave-to {
  opacity: 0;
}
</style>
