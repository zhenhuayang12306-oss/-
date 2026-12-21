<template>
  <el-tour
    v-model="open"
    v-model:current="currentIndex"
    :mask="true"
    :scroll-into-view-options="{ behavior: 'auto', block: 'center' }"
    content-class="shilin-tour-popover"
    @finish="markSeen"
    @close="markSeen"
  >
    <el-tour-step
      v-for="(step, idx) in resolvedSteps"
      :key="idx"
      :target="step.el"
      :title="step.title"
      :description="step.description"
      :placement="step.safePlacement"
    />

    <template #indicators="{ current, total }">
      <div class="tour-indicator-bar">
        <span class="tour-step-badge num-tabular">第 {{ current + 1 }} / {{ total }} 步</span>
        <span v-if="tourLabel" class="tour-label-text">{{ tourLabel }}</span>
        <span class="tour-dots" aria-hidden="true">
          <i v-for="n in total" :key="n" class="tour-dot" :class="{ active: n - 1 === current }"></i>
        </span>
      </div>
    </template>
  </el-tour>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'

export interface TourStepConfig {
  selector: string
  title: string
  description: string
  placement?: 'top' | 'bottom' | 'left' | 'right'
}

const props = withDefaults(defineProps<{
  tourKey: string
  steps: TourStepConfig[]
  tourLabel?: string
  autoStart?: boolean
}>(), {
  tourLabel: '本页交互导览',
  autoStart: true
})

const open = ref(false)
const currentIndex = ref(0)
const resolvedSteps = ref<Array<TourStepConfig & { el?: HTMLElement; safePlacement?: 'top' | 'bottom' | 'left' | 'right' }>>([])

function storageKey() {
  return `ec_tour_seen_${props.tourKey}`
}

/**
 * 智能视口防裁切保护：
 * - 若目标高度超过视口 62%（如整块主内容容器），取消强行附着在顶部，改用居中浮窗保证标题与说明 100% 完整可见；
 * - 若 placement='top' 但目标距顶 < 220px，自动翻转为 'bottom'；
 * - 若 placement='bottom' 但目标距底 < 210px，自动翻转为 'top'（或居中）。
 */
function resolveTargets() {
  const vh = typeof window !== 'undefined' ? window.innerHeight : 900
  const list: Array<TourStepConfig & { el?: HTMLElement; safePlacement?: 'top' | 'bottom' | 'left' | 'right' }> = []

  for (const s of props.steps) {
    const el = document.querySelector<HTMLElement>(s.selector)
    if (!el) continue
    const rect = el.getBoundingClientRect()
    let safePlacement = s.placement || 'bottom'
    let targetEl: HTMLElement | undefined = el

    if (rect.height > vh * 0.62) {
      targetEl = undefined
      safePlacement = 'bottom'
    } else if (safePlacement === 'top' && rect.top < 220) {
      if (rect.bottom > vh - 210) {
        targetEl = undefined
      } else {
        safePlacement = 'bottom'
      }
    } else if (safePlacement === 'bottom' && rect.bottom > vh - 210) {
      if (rect.top < 220) {
        targetEl = undefined
      } else {
        safePlacement = 'top'
      }
    } else if (safePlacement === 'left' && rect.left < 460) {
      safePlacement = rect.top >= 220 ? 'top' : 'bottom'
    }

    list.push({ ...s, el: targetEl, safePlacement })
  }

  // 若当前页签下无匹配锚点（如切换到 Tab 2/3），退化为居中浮窗展示首条引导，确保点击永不静默失效
  if (!list.length && props.steps.length) {
    list.push({ ...props.steps[0], el: undefined, safePlacement: 'bottom' })
  }
  resolvedSteps.value = list
}

async function start(force = false) {
  if (!force && localStorage.getItem(storageKey()) === '1') return
  await nextTick()
  resolveTargets()
  if (resolvedSteps.value.length > 0) {
    currentIndex.value = 0
    open.value = true
  }
}

function markSeen() {
  localStorage.setItem(storageKey(), '1')
}

defineExpose({ start })

onMounted(() => {
  if (props.autoStart) {
    window.setTimeout(() => {
      start(false)
    }, 900)
  }
})
</script>

<style>
.tour-indicator-bar {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.tour-step-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.tour-label-text {
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  white-space: nowrap;
}

.tour-dots {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: 2px;
}

.tour-dot {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: #cbd5e1;
  transition: width 180ms ease, background-color 180ms ease;
}

.tour-dot.active {
  width: 16px;
  background: #1e40af;
}

.el-tour__content {
  border-radius: 14px !important;
  border: 1px solid #dbeafe !important;
  box-shadow: 0 20px 44px rgba(15, 23, 42, 0.18) !important;
  max-width: min(440px, calc(100vw - 24px)) !important;
}

.el-tour__title {
  font-size: 15.5px !important;
  font-weight: 800 !important;
  color: #0f172a !important;
}

.el-tour__body {
  font-size: 13.5px !important;
  line-height: 1.65 !important;
  color: #334155 !important;
}

.el-tour__footer {
  display: flex !important;
  align-items: center !important;
  justify-content: space-between !important;
  gap: 12px !important;
  padding-top: 10px !important;
  border-top: 1px solid #f1f5f9;
}
</style>
