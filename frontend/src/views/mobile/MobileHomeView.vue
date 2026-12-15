<template>
  <div class="m-home">
    <!-- Clean Apple-Health style editorial greeting + hairline balance band -->
    <section class="greeting-block">
      <h1 class="hero-greet">{{ greeting }}，{{ shortName }}</h1>
      <p class="hero-sub">选择下方助老服务，两步完成社区预约上门。</p>

      <div v-if="accountSummary" class="balance-strip num-tabular">
        <div class="b-col">
          <span>当月公益补贴</span>
          <strong>{{ accountSummary.monthlySubsidyBalance ?? 0 }}<small>币</small></strong>
        </div>
        <div class="b-col">
          <span>可用时间币</span>
          <strong>{{ accountSummary.timeCoinBalance ?? 0 }}<small>币</small></strong>
        </div>
      </div>
    </section>

    <!-- Family / Grid Proxy Elder Selector -->
    <section v-if="auth.isFamily || auth.canAccessAdmin" class="section-block">
      <div class="block-head">
        <h2 class="section-title">受益长辈</h2>
        <span class="sub-hint">{{ auth.isFamily ? '亲情代办' : '网格代登' }}</span>
      </div>
      <div v-if="targetElders.length" class="elder-strip">
        <button
          v-for="e in targetElders"
          :key="e.id"
          type="button"
          class="elder-option"
          :class="{ active: selectedElderId === e.id }"
          @click="selectedElderId = e.id"
        >
          <strong>{{ e.name }}</strong>
          <span class="num-tabular">补贴 {{ e.monthlySubsidyBalance ?? 0 }} · 币 {{ e.timeCoinBalance ?? 0 }}</span>
        </button>
      </div>
      <p v-else class="hint">暂无绑定长辈，请前往“我的”页完成亲情绑定。</p>
    </section>

    <!-- 4 High-frequency Services (Tactile architectural monochrome tiles) -->
    <section class="section-block">
      <div class="block-head">
        <h2 class="section-title">常用上门服务</h2>
        <span class="sub-hint">点击选择服务</span>
      </div>

      <div class="shortcut-grid">
        <button
          v-for="c in shortcutCategories"
          :key="c.id"
          type="button"
          class="service-tile"
          :class="{ active: selectedCategory?.id === c.id }"
          @click="pickCategory(c)"
        >
          <span class="sc-icon" v-html="getServiceVisual(c.categoryCode).svg"></span>
          <span class="sc-name">{{ c.categoryName }}</span>
          <span class="sc-tag">{{ getServiceVisual(c.categoryCode).tag }}</span>
          <span class="sc-meta num-tabular">{{ c.baseHours }}小时 · 约{{ (c.baseHours * c.difficultyFactor * 10).toFixed(0) }}币</span>
        </button>
      </div>
    </section>

    <!-- Standard Mode Extra Services -->
    <section v-if="!care.enabled && extraCategories.length" class="section-block">
      <div class="block-head">
        <h2 class="section-title">更多专业帮扶</h2>
      </div>
      <div class="extra-list">
        <button
          v-for="c in extraCategories"
          :key="c.id"
          type="button"
          class="extra-row"
          :class="{ active: selectedCategory?.id === c.id }"
          @click="pickCategory(c)"
        >
          <span class="extra-left">
            <span class="mini-svg" v-html="getServiceVisual(c.categoryCode).svg"></span>
            <strong>{{ c.categoryName }}</strong>
          </span>
          <span class="extra-price num-tabular">{{ (c.baseHours * c.difficultyFactor * 10).toFixed(0) }} 币</span>
        </button>
      </div>
    </section>

    <!-- Step 2: Clean Confirmation Sheet -->
    <section v-if="selectedCategory" class="confirm-sheet">
      <div class="confirm-head">
        <h2 class="section-title">预约 {{ selectedCategory.categoryName }}</h2>
        <p class="info-line num-tabular">
          预计折算 <strong>{{ (selectedCategory.baseHours * selectedCategory.difficultyFactor * 10).toFixed(0) }} 币</strong>，系统将优先消耗当月公益补贴。
        </p>
      </div>

      <van-field v-model="remark" label="备注说明" placeholder="例如：少盐少油，或上午 9 点陪诊" />
      <van-cell title="紧急程度" :border="false" class="urgency-cell">
        <template #right-icon>
          <van-radio-group v-model="urgencyLevel" direction="horizontal">
            <van-radio name="NORMAL">常规</van-radio>
            <van-radio name="URGENT">紧急加急</van-radio>
          </van-radio-group>
        </template>
      </van-cell>

      <van-button type="primary" block :loading="submitting" class="confirm-btn" @click="submitOrder">
        确认预约上门
      </van-button>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { useRouter } from 'vue-router'
import { elderApi, orderApi, systemApi, timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'
import { getServiceVisual, timeGreeting } from '@/utils/serviceMeta'

const auth = useAuthStore()
const care = useElderCareStore()
const router = useRouter()

const greeting = timeGreeting()
const shortName = computed(() => String(auth.user?.realName || '邻居').replace(/\(.*?\)/g, ''))
const categories = ref<any[]>([])
const selectedCategory = ref<any>(null)
const targetElders = ref<any[]>([])
const selectedElderId = ref<number | undefined>(undefined)
const accountSummary = ref<any>(null)
const remark = ref('')
const urgencyLevel = ref('NORMAL')
const submitting = ref(false)

const shortcutCategories = computed(() => categories.value.filter((c) => c.isHomeShortcut === 1))
const extraCategories = computed(() => categories.value.filter((c) => c.isHomeShortcut !== 1))

function pickCategory(c: any) {
  selectedCategory.value = c
}

async function submitOrder() {
  if (!selectedCategory.value) return
  let channel = 'ELDER_SELF'
  if (auth.canAccessAdmin) channel = 'GRID_PROXY'
  else if (auth.isFamily && !auth.isElder) channel = 'FAMILY_PROXY'

  if (channel !== 'ELDER_SELF' && !selectedElderId.value) {
    showFailToast('请先选择受益长辈')
    return
  }
  submitting.value = true
  try {
    await orderApi.create({
      elderId: selectedElderId.value,
      categoryId: selectedCategory.value.id,
      orderChannel: channel,
      urgencyLevel: urgencyLevel.value,
      remark: remark.value || `需要${selectedCategory.value.categoryName}上门协助`
    })
    showSuccessToast('预约成功，已优先抵扣公益补贴')
    remark.value = ''
    router.push('/m/orders')
  } catch {
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  const [cRes, aRes]: any = await Promise.all([
    systemApi.listCategories(),
    timebankApi.getAccount().catch(() => ({ data: null }))
  ])
  categories.value = cRes.data || []
  accountSummary.value = aRes.data
  if (shortcutCategories.value.length) selectedCategory.value = shortcutCategories.value[0]

  if (auth.isFamily) {
    const bRes: any = await elderApi.myBoundElders()
    targetElders.value = (bRes.data || [])
      .filter((b: any) => b.bindStatus === 'APPROVED' && b.elder)
      .map((b: any) => b.elder)
    if (targetElders.value.length) selectedElderId.value = targetElders.value[0].id
  } else if (auth.canAccessAdmin) {
    const eRes: any = await elderApi.list({ pageNum: 1, pageSize: 8 })
    targetElders.value = eRes.data?.records || []
    if (targetElders.value.length) selectedElderId.value = targetElders.value[0].id
  }
})
</script>

<style scoped>
.m-home {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.greeting-block {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 20px 18px 0;
  overflow: hidden;
}

.hero-greet {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.025em;
  color: var(--ink-primary);
  line-height: 1.2;
}

.hero-sub {
  margin: 6px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.balance-strip {
  margin: 18px -18px 0;
  border-top: 1px solid var(--line);
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  background: #fafbfc;
}

.b-col {
  padding: 14px 18px;
  border-right: 1px solid var(--line);
}

.b-col:last-child {
  border-right: none;
}

.b-col span {
  display: block;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.b-col strong {
  display: block;
  margin-top: 4px;
  font-size: 22px;
  font-weight: 700;
  color: var(--ink-primary);
  line-height: 1.15;
}

.b-col strong small {
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-muted);
  margin-left: 3px;
}

.section-block {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.block-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}

.section-title {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--ink-primary);
}

.sub-hint {
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.elder-strip {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 2px;
}

.elder-option {
  appearance: none;
  flex-shrink: 0;
  text-align: left;
  font-family: inherit;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 10px 14px;
  cursor: pointer;
  transition: border-color 150ms var(--ease-out), background-color 150ms var(--ease-out);
}

.elder-option strong {
  display: block;
  font-size: 14.5px;
  color: var(--ink-primary);
}

.elder-option span {
  display: block;
  font-size: 13px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.elder-option.active {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.elder-option.active strong {
  color: var(--accent);
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.service-tile {
  appearance: none;
  font-family: inherit;
  text-align: left;
  min-width: 0;
  width: 100%;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  cursor: pointer;
  transition: border-color 160ms var(--ease-out), background-color 160ms var(--ease-out), transform 160ms var(--ease-out);
}

.service-tile:active {
  transform: scale(0.985);
}

.service-tile.active {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.sc-icon {
  width: 24px;
  height: 24px;
  color: var(--ink-primary);
  display: inline-flex;
  margin-bottom: 4px;
}

.service-tile.active .sc-icon {
  color: var(--accent);
}

.sc-name {
  font-size: 17px;
  font-weight: 700;
  color: var(--ink-primary);
}

.service-tile.active .sc-name {
  color: var(--accent);
}

.sc-tag {
  font-size: 13px;
  color: var(--ink-secondary);
}

.sc-meta {
  font-size: 13px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.extra-list {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 12px;
  overflow: hidden;
}

.extra-row {
  appearance: none;
  width: 100%;
  border: none;
  border-bottom: 1px solid var(--line);
  background: transparent;
  padding: 13px 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-family: inherit;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out);
}

.extra-row:last-child {
  border-bottom: none;
}

.extra-row.active {
  background: var(--accent-soft);
}

.extra-left {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--ink-primary);
}

.mini-svg {
  width: 19px;
  height: 19px;
  display: inline-flex;
  color: var(--accent);
}

.extra-price {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.confirm-sheet {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
}

.confirm-head {
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 8px;
}

.info-line {
  margin: 6px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-secondary);
}

.info-line strong {
  color: var(--accent);
}

.urgency-cell {
  padding-left: 0 !important;
  padding-right: 0 !important;
  background: transparent !important;
}

.confirm-btn {
  margin-top: 12px;
  height: 46px;
  border-radius: 10px;
  font-weight: 600;
}

.hint {
  margin: 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}
</style>
