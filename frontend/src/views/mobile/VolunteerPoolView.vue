<template>
  <div class="pool-page">
    <div class="page-head">
      <div>
        <h1 class="section-title">社区志愿任务池</h1>
        <p class="sub-hint">认领后服务期间自动解锁老人联系电话与门牌</p>
      </div>
      <button type="button" class="refresh-btn" @click="loadPool">刷新</button>
    </div>

    <div v-if="!orders.length" class="empty-box">暂时没有待认领的助老任务</div>

    <div v-else class="task-list">
      <article v-for="o in orders" :key="o.id" class="task-item">
        <div class="task-top">
          <div class="task-main">
            <h2 class="task-title">
              {{ o.categoryName }}服务
              <span v-if="o.urgencyLevel === 'URGENT'" class="urgent-text">加急</span>
            </h2>
            <p class="task-loc">{{ o.serviceGridName }} {{ o.serviceBuildingName }}</p>
          </div>
          <div class="task-reward num-tabular">+{{ o.estimatedCoins }} 币</div>
        </div>

        <div class="task-details">
          <p class="meta">受益长辈：{{ o.elderName }}（{{ o.elderPhone }}）</p>
          <p class="meta">说明：{{ o.remark }}</p>
          <p class="meta-foot num-tabular">门牌 {{ o.serviceRoomNo }} · 单号 {{ o.orderNo }}</p>
        </div>

        <van-button
          v-if="auth.isVolunteer"
          type="primary"
          block
          class="grab-btn"
          :loading="grabbingId === o.id"
          @click="grab(o.id)"
        >
          认领任务
        </van-button>
      </article>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showSuccessToast } from 'vant'
import { useRouter } from 'vue-router'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const orders = ref<any[]>([])
const grabbingId = ref<number | null>(null)

async function loadPool() {
  const res: any = await orderApi.listPool({ pageNum: 1, pageSize: 20 })
  orders.value = res.data?.records || []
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

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.section-title {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
}

.sub-hint {
  margin: 4px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.refresh-btn {
  appearance: none;
  border: 1px solid var(--line);
  background: var(--bg-surface);
  color: var(--ink-primary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  padding: 6px 12px;
  border-radius: 8px;
  cursor: pointer;
}

.empty-box {
  text-align: center;
  padding: 56px 16px;
  color: var(--ink-muted);
  font-size: var(--text-body);
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-item {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px;
}

.task-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.task-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--ink-primary);
  display: flex;
  align-items: center;
  gap: 8px;
}

.urgent-text {
  font-size: 13px;
  font-weight: 700;
  color: var(--status-danger);
}

.task-loc {
  margin: 3px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.task-reward {
  font-size: 18px;
  font-weight: 700;
  color: var(--accent);
  white-space: nowrap;
}

.task-details {
  padding-top: 10px;
}

.meta {
  margin: 4px 0;
  font-size: var(--text-body);
  color: var(--ink-secondary);
}

.meta-foot {
  margin: 8px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.grab-btn {
  margin-top: 14px;
  height: 44px;
  border-radius: 10px;
  font-weight: 600;
}
</style>
