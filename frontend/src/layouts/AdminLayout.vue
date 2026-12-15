<template>
  <el-container class="admin-shell">
    <el-aside width="232px" class="admin-aside">
      <div class="brand" @click="$router.push('/admin/dashboard')">
        <span class="brand-wordmark">时邻</span>
        <span class="brand-role-note">{{ auth.isAdmin ? '社区治理台' : '网格工作台' }}</span>
      </div>

      <el-menu :default-active="$route.path" router class="modern-menu">
        <el-menu-item index="/admin/dashboard">
          <el-icon><DataAnalysis /></el-icon>
          <span>老龄态势大屏</span>
        </el-menu-item>
        <el-menu-item index="/admin/elders">
          <el-icon><User /></el-icon>
          <span>老人健康档案</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <el-icon><List /></el-icon>
          <span>工单智能调度</span>
        </el-menu-item>
        <el-menu-item index="/admin/reviews">
          <el-icon><Warning /></el-icon>
          <span>异常工单复核</span>
        </el-menu-item>
        <el-menu-item index="/admin/timebank">
          <el-icon><Coin /></el-icon>
          <span>时间银行与驿站</span>
        </el-menu-item>
        <el-menu-item v-if="auth.isAdmin" index="/admin/system">
          <el-icon><Setting /></el-icon>
          <span>权限与算法配置</span>
        </el-menu-item>
      </el-menu>

      <div class="aside-footer">
        <div class="aside-account">
          <strong>{{ shortName }}</strong>
          <span>{{ auth.isAdmin ? '居委会管理员' : '社区网格员' }}</span>
        </div>
        <div class="aside-links">
          <button type="button" class="text-action" @click="$router.push('/portal')">门户展示</button>
          <button type="button" class="text-action" @click="$router.push('/m/home')">移动关怀端</button>
        </div>
      </div>
    </el-aside>

    <el-container class="admin-body">
      <el-header class="admin-header">
        <div class="header-context">
          <span class="context-title">{{ currentPageTitle }}</span>
        </div>
        <div class="header-actions">
          <button type="button" class="header-btn" @click="$router.push('/admin/dashboard')">打开全屏大屏</button>
          <button type="button" class="header-btn is-danger" @click="handleLogout">退出登录</button>
        </div>
      </el-header>

      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const shortName = computed(() => String(auth.user?.realName || '管理员').replace(/\(.*?\)/g, ''))

const titleMap: Record<string, string> = {
  '/admin/elders': '老人健康档案库',
  '/admin/orders': '助老工单调度台',
  '/admin/reviews': '异常履约人工复核',
  '/admin/timebank': '时间银行与爱心驿站',
  '/admin/system': '算法权重与权限审计'
}

const currentPageTitle = computed(() => titleMap[route.path] || '社区治理工作台')

async function handleLogout() {
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
  background: var(--bg-page);
}

.admin-aside {
  position: sticky;
  top: 0;
  height: 100vh;
  background: var(--bg-surface);
  border-right: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  padding: 0 12px 18px;
}

.brand {
  height: 58px;
  padding: 0 12px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  cursor: pointer;
  border-bottom: 1px solid var(--line);
  margin-bottom: 12px;
}

.brand-wordmark {
  font-size: 21px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--ink-primary);
}

.brand-role-note {
  font-size: 13px;
  color: var(--ink-muted);
  font-weight: 500;
}

.modern-menu {
  border-right: none !important;
  background: transparent !important;
  flex: 1;
}

.modern-menu :deep(.el-menu-item) {
  height: 40px;
  line-height: 40px;
  border-radius: 8px;
  margin-bottom: 3px;
  padding: 0 12px !important;
  color: var(--ink-secondary);
  font-size: 14.5px;
  font-weight: 500;
  transition: background-color 150ms var(--ease-out), color 150ms var(--ease-out);
}

.modern-menu :deep(.el-menu-item:hover) {
  background: var(--bg-page) !important;
  color: var(--ink-primary);
}

.modern-menu :deep(.el-menu-item.is-active) {
  background: var(--accent-soft) !important;
  color: var(--accent) !important;
  font-weight: 600;
}

.aside-footer {
  margin-top: auto;
  padding: 14px 12px 0;
  border-top: 1px solid var(--line);
}

.aside-account strong {
  display: block;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink-primary);
}

.aside-account span {
  display: block;
  font-size: 13px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.aside-links {
  margin-top: 12px;
  display: flex;
  gap: 14px;
}

.text-action {
  appearance: none;
  border: none;
  background: transparent;
  padding: 0;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-secondary);
  cursor: pointer;
  transition: color 150ms var(--ease-out);
}

.text-action:hover {
  color: var(--accent);
}

.admin-body {
  min-width: 0;
}

.admin-header {
  height: 58px !important;
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
}

.context-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink-primary);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-btn {
  appearance: none;
  border: 1px solid var(--line);
  background: var(--bg-surface);
  color: var(--ink-primary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  padding: 7px 14px;
  border-radius: 8px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), border-color 150ms var(--ease-out), color 150ms var(--ease-out);
}

.header-btn:hover {
  background: var(--bg-page);
  border-color: var(--line-strong);
}

.header-btn.is-danger:hover {
  color: var(--status-danger);
  border-color: #f5c2c2;
  background: var(--status-danger-soft);
}

.admin-main {
  background: var(--bg-page);
  padding: 24px 28px;
}
</style>
