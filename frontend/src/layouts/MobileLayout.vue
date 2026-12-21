<template>
  <div class="mobile-viewport">
    <div class="mobile-shell">
      <header class="care-bar" data-tour="m-topbar">
        <router-link to="/portal" class="care-brand">
          <span class="care-seal">时</span>
          <span class="care-wordmark">时邻</span>
        </router-link>
        <div class="care-actions">
          <button type="button" class="care-guide-btn" @click="guideOpen = true">
            <PhCompass :size="15" weight="duotone" />
            <span>指引</span>
          </button>
          <button
            type="button"
            class="care-toggle-btn"
            :class="{ active: care.enabled }"
            data-tour="m-care-btn"
            @click="care.toggle()"
          >
            {{ care.enabled ? '退出长辈模式' : '长辈关怀模式' }}
          </button>
        </div>
      </header>

      <main class="mobile-content" data-tour="m-content">
        <router-view v-slot="{ Component }">
          <Transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </Transition>
        </router-view>
      </main>

      <div class="tabbar-holder" data-tour="m-tabbar">
        <van-tabbar route :fixed="false" active-color="#1e40af" inactive-color="#64748b" class="custom-tabbar">
          <van-tabbar-item replace to="/m/home">
            <template #icon="{ active }">
              <span class="tab-ic-pill" :class="{ active }">
                <PhHouse :size="20" :weight="active ? 'duotone' : 'regular'" />
              </span>
            </template>
            首页
          </van-tabbar-item>

          <van-tabbar-item v-if="auth.isVolunteer || auth.canAccessAdmin" replace to="/m/pool">
            <template #icon="{ active }">
              <span class="tab-ic-pill" :class="{ active }">
                <PhFire :size="20" :weight="active ? 'duotone' : 'regular'" />
              </span>
            </template>
            任务池
          </van-tabbar-item>

          <van-tabbar-item replace to="/m/orders">
            <template #icon="{ active }">
              <span class="tab-ic-pill" :class="{ active }">
                <PhClipboardText :size="20" :weight="active ? 'duotone' : 'regular'" />
              </span>
            </template>
            进度
          </van-tabbar-item>

          <van-tabbar-item replace to="/m/timebank">
            <template #icon="{ active }">
              <span class="tab-ic-pill" :class="{ active }">
                <PhWallet :size="20" :weight="active ? 'duotone' : 'regular'" />
              </span>
            </template>
            时间银行
          </van-tabbar-item>

          <van-tabbar-item replace to="/m/profile">
            <template #icon="{ active }">
              <span class="tab-ic-pill" :class="{ active }">
                <PhUser :size="20" :weight="active ? 'duotone' : 'regular'" />
              </span>
            </template>
            我的
          </van-tabbar-item>
        </van-tabbar>
      </div>

      <GuideDrawer v-model="guideOpen" @replay-tour="replayMobileTour" />
      <ProductTour
        ref="mobileTourRef"
        tour-key="mobile_care_v2"
        tour-label="移动端关怀指引"
        :steps="mobileTourSteps"
        :auto-start="true"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { PhClipboardText, PhCompass, PhFire, PhHouse, PhUser, PhWallet } from '@phosphor-icons/vue'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'
import GuideDrawer from '@/components/GuideDrawer.vue'
import ProductTour, { type TourStepConfig } from '@/components/ProductTour.vue'

const auth = useAuthStore()
const care = useElderCareStore()

const guideOpen = ref(false)
const mobileTourRef = ref<InstanceType<typeof ProductTour> | null>(null)

const mobileTourSteps: TourStepConfig[] = [
  {
    selector: '[data-tour="m-care-btn"]',
    title: '1/3 · 一键切换长辈大字关怀模式',
    description: '点击这里即可一键放大全屏字号与按钮，高对比易点击；旁边的「指引」按钮可随时打开使用手册。',
    placement: 'bottom'
  },
  {
    selector: '[data-tour="m-content"]',
    title: '2/3 · 两步预约助老服务',
    description: '在这里直接点选助餐、陪诊、保洁或代购，下单优先自动抵扣每月社区公益补贴。',
    placement: 'bottom'
  },
  {
    selector: '[data-tour="m-tabbar"]',
    title: '3/3 · 底部快捷导航',
    description: '可随时查看服务进度与完工现场水印照、管理时间银行亲情转赠或志愿者任务抢单。',
    placement: 'top'
  }
]

function replayMobileTour() {
  mobileTourRef.value?.start(true)
}
</script>

<style scoped>
.mobile-viewport {
  min-height: 100vh;
  background: #e6ecf5;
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
  box-shadow: 0 18px 48px rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
}

.care-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--line);
  padding: 11px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.care-brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
}

.care-seal {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #1e40af;
  color: #ffffff;
  font-size: 14px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.care-wordmark {
  font-size: 19px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #13295c;
}

.care-actions {
  display: flex;
  align-items: center;
  gap: 7px;
}

.care-guide-btn {
  appearance: none;
  border: 1px solid var(--line-strong);
  background: var(--bg-surface);
  color: var(--ink-secondary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  padding: 6px 11px;
  border-radius: 999px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
}

.care-toggle-btn {
  appearance: none;
  border: 1px solid rgba(30, 64, 175, 0.28);
  background: #eff6ff;
  color: #1e40af;
  font-family: inherit;
  font-size: 13px;
  font-weight: 700;
  padding: 6px 13px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 160ms var(--ease-out), border-color 160ms var(--ease-out), color 160ms var(--ease-out);
}

.care-toggle-btn.active {
  background: #1e40af;
  border-color: #1e40af;
  color: #ffffff;
}

.mobile-content {
  flex: 1;
  padding: 16px 15px 96px;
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
  background: rgba(255, 255, 255, 0.97);
  backdrop-filter: blur(12px);
}

.custom-tabbar {
  height: 58px;
}

.tab-ic-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 26px;
  border-radius: 999px;
  transition: background-color 180ms var(--ease-out), transform 180ms var(--ease-out);
}

.tab-ic-pill.active {
  background: #eff6ff;
  transform: translateY(-1px);
}
</style>
