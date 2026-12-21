<template>
  <div ref="pageRef" class="pool-page">
    <div class="pool-header">
      <div>
        <div class="head-title-row">
          <h1 class="section-title">社区志愿任务池</h1>
          <span class="count-pill num-tabular">{{ filteredOrders.length }} 单可认领</span>
        </div>
        <p class="sub-hint">分布式锁防超抢 · 接单后自动解锁老人电话与门牌</p>
      </div>
      <button type="button" class="refresh-btn" @click="loadPool">
        <PhArrowsClockwise :size="15" />刷新
      </button>
    </div>

    <!-- Filter Pills -->
    <div class="filter-bar">
      <button
        type="button"
        class="filter-pill"
        :class="{ active: filterMode === 'ALL' }"
        @click="switchFilter('ALL', $event)"
      >
        全部任务
      </button>
      <button
        type="button"
        class="filter-pill"
        :class="{ active: filterMode === 'URGENT' }"
        @click="switchFilter('URGENT', $event)"
      >
        仅看加急
      </button>
      <button
        type="button"
        class="filter-pill"
        :class="{ active: filterMode === 'REWARD' }"
        @click="switchFilter('REWARD', $event)"
      >
        高奖励优先
      </button>
    </div>

    <div v-if="!filteredOrders.length" class="empty-box">
      <PhCheckCircle :size="34" weight="duotone" class="empty-ic" />
      <strong>当前暂无待认领助老任务</strong>
      <span>稍后刷新即可查看社区最新互助需求</span>
    </div>

    <div v-else class="task-list">
      <article
        v-for="o in filteredOrders"
        :key="o.id"
        class="task-item"
        :class="{ 'is-urgent': o.urgencyLevel === 'URGENT' }"
      >
        <div class="task-top">
          <div class="task-main">
            <h2 class="task-title">
              <span>{{ o.categoryName }}服务</span>
              <span v-if="o.urgencyLevel === 'URGENT'" class="urgent-badge">
                <i class="urgent-pulse"></i>加急
              </span>
            </h2>
            <p class="task-loc">
              <PhMapPin :size="14" weight="duotone" />
              {{ o.serviceGridName }} {{ o.serviceBuildingName }}
            </p>
          </div>
          <div class="task-reward num-tabular">+{{ o.estimatedCoins }}<small>币</small></div>
        </div>

        <div class="task-details">
          <p class="meta">受益长辈：<b>{{ o.elderName }}</b>（{{ o.elderPhone }}）</p>
          <p class="meta">需求说明：{{ o.remark }}</p>
          <div class="meta-foot num-tabular">
            <span><PhLockSimple :size="13" />门牌 {{ o.serviceRoomNo }}</span>
            <span>单号 {{ o.orderNo }}</span>
          </div>
        </div>

        <van-button
          v-if="auth.isVolunteer"
          type="primary"
          block
          class="grab-btn"
          :loading="grabbingId === o.id"
          @click="grab(o.id)"
        >
          立即认领并开始履约
        </van-button>
      </article>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'
import { PhArrowsClockwise, PhCheckCircle, PhLockSimple, PhMapPin } from '@phosphor-icons/vue'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const router = useRouter()
const { staggerReveal, springTap } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const orders = ref<any[]>([])
const grabbingId = ref<number | null>(null)
const filterMode = ref<'ALL' | 'URGENT' | 'REWARD'>('ALL')

const filteredOrders = computed(() => {
  const list = [...orders.value]
  if (filterMode.value === 'URGENT') {
    return list.filter((o) => o.urgencyLevel === 'URGENT')
  }
  if (filterMode.value === 'REWARD') {
    return list.sort((a, b) => Number(b.estimatedCoins || 0) - Number(a.estimatedCoins || 0))
  }
  return list
})

async function switchFilter(mode: 'ALL' | 'URGENT' | 'REWARD', ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
  filterMode.value = mode
  await nextTick()
  staggerReveal(pageRef.value, '.task-item', { y: 12, duration: 0.4, stagger: 0.045 })
}

async function loadPool() {
  const res: any = await orderApi.listPool({ pageNum: 1, pageSize: 20 })
  orders.value = res.data?.records || []
  await nextTick()
  staggerReveal(pageRef.value, '.task-item', { y: 12, duration: 0.42, stagger: 0.05 })
}

async function grab(id: number) {
  grabbingId.value = id
  try {
    await orderApi.grab(id)
    showSuccessToast('认领成功，已解锁老人联系方式')
    router.push('/m/orders')
  } catch {
    await loadPool()
  } finally {
    grabbingId.value = null
  }
}

onMounted(loadPool)
</script>

<style scoped>
.pool-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.pool-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}

.head-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-title {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
}

.count-pill {
  font-size: 12px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
}

.sub-hint {
  margin: 4px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.refresh-btn {
  appearance: none;
  border: 1px solid var(--line-strong);
  background: var(--bg-surface);
  color: var(--ink-primary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 11px;
  border-radius: 999px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
}

.filter-bar {
  display: flex;
  gap: 8px;
}

.filter-pill {
  appearance: none;
  font-family: inherit;
  border: 1px solid var(--line-strong);
  background: var(--bg-surface);
  color: var(--ink-secondary);
  font-size: 13px;
  font-weight: 600;
  padding: 6px 13px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 150ms var(--ease-out);
}

.filter-pill.active {
  background: #1e40af;
  border-color: #1e40af;
  color: #ffffff;
}

.empty-box {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 15px;
  padding: 46px 18px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  text-align: center;
  color: var(--ink-muted);
}

.empty-ic {
  color: #059669;
}

.empty-box strong {
  color: var(--ink-primary);
  font-size: 15px;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-item {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 15px;
  padding: 15px 16px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
}

.task-item.is-urgent {
  border-left: 4px solid #dc2626;
}

.task-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 11px;
  border-bottom: 1px solid var(--line);
}

.task-title {
  margin: 0;
  font-size: 16.5px;
  font-weight: 700;
  color: var(--ink-primary);
  display: flex;
  align-items: center;
  gap: 8px;
}

.urgent-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  background: #fef2f2;
  color: #dc2626;
}

.urgent-pulse {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #dc2626;
  animation: urgPulse 1.6s infinite;
}

@keyframes urgPulse {
  0% {
    box-shadow: 0 0 0 0 rgba(220, 38, 38, 0.55);
  }
  70% {
    box-shadow: 0 0 0 6px rgba(220, 38, 38, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(220, 38, 38, 0);
  }
}

.task-loc {
  margin: 4px 0 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.task-reward {
  padding: 4px 10px;
  border-radius: 10px;
  background: #fffbeb;
  color: #b45309;
  font-size: 18px;
  font-weight: 800;
  white-space: nowrap;
}

.task-reward small {
  font-size: 12px;
  margin-left: 2px;
}

.task-details {
  padding-top: 10px;
}

.meta {
  margin: 4px 0;
  font-size: var(--text-body);
  color: var(--ink-secondary);
}

.meta b {
  color: var(--ink-primary);
}

.meta-foot {
  margin-top: 9px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.meta-foot span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.grab-btn {
  margin-top: 14px;
  height: 46px;
  border-radius: 11px;
  font-weight: 700;
}
</style>
