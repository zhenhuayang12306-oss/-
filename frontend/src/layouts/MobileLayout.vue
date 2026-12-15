<template>
  <div class="mobile-viewport">
    <div class="mobile-shell">
      <header class="care-bar">
        <router-link to="/portal" class="care-wordmark">时邻</router-link>
        <button
          type="button"
          class="care-toggle-btn"
          :class="{ active: care.enabled }"
          @click="care.toggle()"
        >
          {{ care.enabled ? '退出长辈模式' : '长辈关怀模式' }}
        </button>
      </header>

      <main class="mobile-content">
        <router-view />
      </main>

      <div class="tabbar-holder">
        <van-tabbar route :fixed="false" active-color="#0c5a46" inactive-color="#64748b">
          <van-tabbar-item replace to="/m/home" icon="wap-home-o">首页</van-tabbar-item>
          <van-tabbar-item v-if="auth.isVolunteer || auth.canAccessAdmin" replace to="/m/pool" icon="fire-o">任务池</van-tabbar-item>
          <van-tabbar-item replace to="/m/orders" icon="orders-o">进度</van-tabbar-item>
          <van-tabbar-item replace to="/m/timebank" icon="gold-coin-o">时间银行</van-tabbar-item>
          <van-tabbar-item replace to="/m/profile" icon="user-o">我的</van-tabbar-item>
        </van-tabbar>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'

const auth = useAuthStore()
const care = useElderCareStore()
</script>

<style scoped>
.mobile-viewport {
  min-height: 100vh;
  background: #e9edf2;
  display: flex;
  justify-content: center;
}

.mobile-shell {
  width: 100%;
  max-width: 440px;
  min-height: 100vh;
  background: var(--bg-page);
  position: relative;
  border-inline: 1px solid var(--line);
  display: flex;
  flex-direction: column;
}

.care-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--line);
  padding: 12px 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.care-wordmark {
  font-size: 21px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--ink-primary);
  text-decoration: none;
}

.care-toggle-btn {
  appearance: none;
  border: 1px solid var(--line-strong);
  background: var(--bg-surface);
  color: var(--ink-primary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 160ms var(--ease-out), border-color 160ms var(--ease-out), color 160ms var(--ease-out);
}

.care-toggle-btn.active {
  background: var(--accent);
  border-color: var(--accent);
  color: #ffffff;
}

.mobile-content {
  flex: 1;
  padding: 18px 16px 92px;
}

.tabbar-holder {
  position: fixed;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 440px;
  z-index: 30;
  border-top: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(12px);
}
</style>
