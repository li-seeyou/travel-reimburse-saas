<template>
  <div class="layout-container">
    <!-- 移动端顶部条（< 992px 显示） -->
    <div v-if="isMobileOrTablet" class="mobile-header">
      <button class="hamburger" @click="drawerOpen = true" aria-label="打开菜单">
        <el-icon><Expand /></el-icon>
      </button>
      <div class="mobile-header__brand">
        <span class="mobile-header__logo">云途智报</span>
      </div>
      <div class="mobile-header__user">
        <el-avatar :size="30" :src="userStore.userInfo?.avatar" class="mobile-avatar">
          {{ userStore.userInfo?.empName?.charAt(0) }}
        </el-avatar>
      </div>
    </div>

    <el-container class="layout-body">
      <!-- 桌面端侧边栏（>= 992px 显示） -->
      <el-aside v-if="!isMobileOrTablet" :width="isCollapse ? '64px' : '220px'" class="sidebar">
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
            <el-sub-menu v-if="item && item.meta && item.children && item.children.length > 1 && !item.meta.singleMenu" :index="item.path">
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
            <el-menu-item v-else-if="item && item.meta && item.meta.singleMenu && item.children && item.children.length" :index="item.children[0].path">
              <el-icon><component :is="item.meta.icon" /></el-icon>
              <span>{{ item.meta.title }}</span>
            </el-menu-item>
            <el-menu-item v-else-if="item && item.meta && !item.meta.hidden" :index="item.path">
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

    <!-- 移动端抽屉菜单 -->
    <el-drawer
      v-model="drawerOpen"
      direction="ltr"
      :with-header="false"
      :size="drawerSize"
      class="mobile-drawer"
    >
      <div class="drawer-content">
        <div class="drawer-header">
          <div class="drawer-logo">
            <div class="logo-mark">
              <svg width="22" height="22" viewBox="0 0 36 36" fill="none">
                <path d="M18 3L32 10V26L18 33L4 26V10L18 3Z" fill="rgba(255,255,255,0.2)" stroke="rgba(255,255,255,0.7)" stroke-width="1.5"/>
                <path d="M18 10L26 14.5V23.5L18 28L10 23.5V14.5L18 10Z" fill="rgba(255,255,255,0.45)"/>
                <path d="M14 18L18 20.5L22 18L18 15.5L14 18Z" fill="white"/>
              </svg>
            </div>
            <span class="drawer-logo-text">云途智报</span>
          </div>
          <button class="drawer-close" @click="drawerOpen = false" aria-label="关闭菜单">
            <el-icon><Close /></el-icon>
          </button>
        </div>

        <el-menu
          :default-active="activeMenu"
          :router="true"
          class="drawer-menu"
          @select="drawerOpen = false"
        >
          <template v-for="item in menus" :key="item.path">
            <el-sub-menu v-if="item && item.meta && item.children && item.children.length > 1 && !item.meta.singleMenu" :index="item.path">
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
            <el-menu-item v-else-if="item && item.meta && item.meta.singleMenu && item.children && item.children.length" :index="item.children[0].path">
              <el-icon><component :is="item.meta.icon" /></el-icon>
              <span>{{ item.meta.title }}</span>
            </el-menu-item>
            <el-menu-item v-else-if="item && item.meta && !item.meta.hidden" :index="item.path">
              <el-icon><component :is="item.meta.icon" /></el-icon>
              <span>{{ item.meta.title }}</span>
            </el-menu-item>
          </template>
        </el-menu>

        <div class="drawer-footer">
          <div class="drawer-user-card" @click="handleCommand('profile'); drawerOpen = false">
            <el-avatar :size="36" :src="userStore.userInfo?.avatar" class="drawer-avatar">
              {{ userStore.userInfo?.empName?.charAt(0) }}
            </el-avatar>
            <div class="drawer-user-info">
              <span class="drawer-user-name">{{ userStore.userInfo?.empName || '未登录' }}</span>
              <span class="drawer-user-role">{{ userStore.userInfo?.roleName || '' }}</span>
            </div>
          </div>
          <button class="drawer-logout" @click="handleCommand('logout'); drawerOpen = false">
            <el-icon><SwitchButton /></el-icon><span>退出登录</span>
          </button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { asyncRoutes } from '@/router'
import {
  ArrowDown, User, SwitchButton, Expand, Close
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isCollapse = ref(false)
const drawerOpen = ref(false)
const windowWidth = ref(typeof window !== 'undefined' ? window.innerWidth : 1200)

const updateWidth = () => {
  windowWidth.value = window.innerWidth
}

const isMobileOrTablet = computed(() => windowWidth.value < 992)
const isMidScreen = computed(() => windowWidth.value >= 992 && windowWidth.value < 1200)

// 中屏自动折叠
const effectiveCollapse = computed(() => isCollapse.value || isMidScreen.value)

// 移动端抽屉：极窄屏（< 360px）用 80vw，普通 mobile 用 280px
const drawerSize = computed(() => windowWidth.value < 360 ? '80vw' : '280px')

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
  window.addEventListener('resize', updateWidth)
  if (!userStore.userInfo) {
    userStore.getUserInfo()
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', updateWidth)
})
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.layout-container {
  height: 100vh;
  width: 100vw;
  position: relative;
}

// ── 移动端顶部条（< 992px） ──
.mobile-header {
  display: none;
  position: fixed;
  top: 0; left: 0; right: 0;
  height: $header-mobile-height;
  background: #0f172a;
  color: #fff;
  z-index: 999;
  align-items: center;
  padding: 0 12px;
  padding-top: $safe-area-top;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.12);

  @media (max-width: 991px) { display: flex; }

  .hamburger {
    width: 36px; height: 36px;
    background: transparent;
    border: none;
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    border-radius: 8px;
    transition: background 0.18s;
    .el-icon { font-size: 20px; }
    &:hover { background: rgba(255, 255, 255, 0.08); }
  }

  &__brand {
    flex: 1;
    display: flex;
    justify-content: center;
  }

  &__logo {
    font-size: 15px;
    font-weight: 600;
    letter-spacing: 0.5px;
  }

  .mobile-avatar {
    background: linear-gradient(135deg, $brand-primary, $brand-primary-2);
    color: #fff;
    font-weight: 600;
  }
}

.layout-body {
  height: 100%;

  @media (max-width: 991px) {
    padding-top: $header-mobile-height;
  }
}

.sidebar {
  background: #0f172a;
  transition: width 0.25s ease;
  overflow: visible;
  position: relative;
  z-index: 100;
  display: flex;
  flex-direction: column;
  border-right: 1px solid #1e293b;

  @media (max-width: 991px) { display: none; }

  .logo {
    height: 60px;
    display: flex;
    align-items: center;
    justify-content: center;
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
      line-height: 32px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  .sidebar-menu {
    border-right: none;
    flex: 1;
    overflow-y: auto;
    overflow-x: hidden;
    background: transparent !important;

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
    position: relative;
    z-index: 2000;

    // el-dropdown 默认是 inline-block，会按内容收缩，
    // 这里强制让下拉触发器撑满父容器，使内部的 .user-card 居中生效
    :deep(.el-dropdown) { display: block; width: 100%; }

    &.collapsed {
      padding: 12px 8px;
      display: flex;
      justify-content: center;
      .user-card { justify-content: center; padding: 0; }
    }

    .user-card {
      display: flex;
      align-items: center;
      justify-content: center;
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
        display: flex;
        flex-direction: column;
        justify-content: center;
        align-items: center;
        gap: 3px;
        height: 34px;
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

  @media (max-width: 1199px) { padding: 16px 18px; }
  // 移动端：减掉顶部 mobile-header 高度，padding 由 main-content 统一控制
  @media (max-width: 991px) {
    padding: 14px 14px;
    height: calc(100vh - #{$header-mobile-height});
  }
  @media (max-width: 479px) { padding: 12px 10px; }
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

// ── 移动端抽屉菜单 ──
:deep(.mobile-drawer) {
  .el-drawer__body { padding: 0; }
}
</style>

<style lang="scss">
// 非 scoped：抽屉内容样式（不受 Layout 作用域限制）
.drawer-content {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #0f172a;
  color: #fff;
  padding-top: env(safe-area-inset-top);
  padding-bottom: env(safe-area-inset-bottom);
}

.drawer-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 18px 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.drawer-logo {
  display: flex;
  align-items: center;
  gap: 10px;

  .logo-mark {
    width: 32px; height: 32px;
    border-radius: 8px;
    background: linear-gradient(135deg, #5b6bf5 0%, #7c3aed 100%);
    display: flex; align-items: center; justify-content: center;
    box-shadow: 0 4px 12px rgba(91, 107, 245, 0.3);
  }

  .drawer-logo-text {
    font-size: 16px;
    font-weight: 600;
    color: #f8fafc;
    letter-spacing: 0.5px;
  }
}

.drawer-close {
  width: 34px; height: 34px;
  border: none;
  background: transparent;
  color: rgba(255, 255, 255, 0.6);
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.18s;
  &:hover { background: rgba(255, 255, 255, 0.08); color: #fff; }
}

.drawer-menu {
  flex: 1;
  overflow-y: auto;
  background: transparent !important;
  border: none !important;
  padding: 8px 0;

  .el-menu { background: transparent; border: none; }
  .el-menu-item, .el-sub-menu__title {
    color: #94a3b8;
    height: 46px;
    line-height: 46px;
    margin: 2px 12px;
    border-radius: 8px;
    font-size: 14px;
    font-weight: 500;
    .el-icon { font-size: 18px; color: #94a3b8; margin-right: 12px; }
    &:hover {
      background: rgba(91, 107, 245, 0.08) !important;
      color: #cbd5e1 !important;
      .el-icon { color: #cbd5e1; }
    }
  }
  .el-menu-item.is-active {
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.25), rgba(124, 58, 237, 0.25)) !important;
    color: #fff !important;
    .el-icon { color: #fff; }
  }
  .el-sub-menu .el-menu-item {
    margin: 2px 16px 2px 20px;
    font-size: 13.5px;
    padding-left: 16px !important;
    &.is-active {
      background: rgba(91, 107, 245, 0.2) !important;
      color: #fff !important;
    }
  }
}

.drawer-footer {
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  padding: 14px 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.drawer-user-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.04);
  cursor: pointer;
  transition: background 0.2s;
  &:hover { background: rgba(255, 255, 255, 0.08); }

  .drawer-avatar {
    flex-shrink: 0;
    background: linear-gradient(135deg, #5b6bf5, #7c3aed);
    color: #fff;
    font-weight: 600;
  }

  .drawer-user-info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  .drawer-user-name {
    font-size: 14px;
    font-weight: 600;
    color: #f1f5f9;
    line-height: 1.3;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .drawer-user-role {
    font-size: 12px;
    color: #94a3b8;
    line-height: 1.3;
  }
}

.drawer-logout {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 40px;
  background: rgba(239, 68, 68, 0.15);
  border: 1px solid rgba(239, 68, 68, 0.3);
  border-radius: 8px;
  color: #fca5a5;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.18s;
  &:hover {
    background: rgba(239, 68, 68, 0.25);
    color: #fff;
  }
  .el-icon { font-size: 14px; }
}
</style>