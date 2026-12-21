<template>
  <div ref="pageRef" class="m-home">
    <!-- Civic Blue Warm Greeting Hero + Animated Balance Strip -->
    <section class="greeting-hero reveal-item">
      <div class="hero-top">
        <span class="hero-pill"><PhShieldCheck :size="14" weight="duotone" />社区公益兜底已启用</span>
        <h1 class="hero-greet">{{ greeting }}，{{ shortName }}</h1>
        <p class="hero-sub">选择下方常用助老服务，两步预约网格认证志愿者上门。</p>
      </div>

      <div v-if="accountSummary" class="balance-strip num-tabular">
        <div class="b-col">
          <span>当月公益补贴</span>
          <strong>{{ animBal.subsidy }}<small>币</small></strong>
        </div>
        <div class="b-divider"></div>
        <div class="b-col">
          <span>可用时间币</span>
          <strong>{{ animBal.coins }}<small>币</small></strong>
        </div>
      </div>
    </section>

    <!-- Family / Grid Proxy Elder Selector -->
    <section v-if="auth.isFamily || auth.canAccessAdmin" class="section-block reveal-item">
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
          @click="selectElder(e.id, $event)"
        >
          <strong>{{ e.name }}</strong>
          <span class="num-tabular">补贴 {{ e.monthlySubsidyBalance ?? 0 }} · 币 {{ e.timeCoinBalance ?? 0 }}</span>
        </button>
      </div>
      <p v-else class="hint">暂无绑定长辈，请前往“我的”页完成亲情绑定。</p>
    </section>

    <!-- 4 High-frequency Services (Tactile Pastel Semantic Tiles + Phosphor Duotone Icons) -->
    <section class="section-block reveal-item">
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
          :class="[tileTone(c.categoryCode), { active: selectedCategory?.id === c.id }]"
          @click="pickCategory(c, $event)"
        >
          <div class="tile-top-row">
            <span class="sc-icon-box">
              <component :is="tileIcon(c.categoryCode)" :size="24" weight="duotone" />
            </span>
            <span v-if="selectedCategory?.id === c.id" class="picked-check">
              <PhCheckCircle :size="18" weight="fill" />
            </span>
          </div>
          <span class="sc-name">{{ c.categoryName }}</span>
          <span class="sc-tag">{{ getServiceVisual(c.categoryCode).tag }}</span>
          <span class="sc-meta num-tabular">{{ c.baseHours }}小时 · 约 {{ calcCoins(c) }} 币</span>
        </button>
      </div>
    </section>

    <!-- Standard Mode Extra Services -->
    <section v-if="!care.enabled && extraCategories.length" class="section-block reveal-item">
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
          @click="pickCategory(c, $event)"
        >
          <span class="extra-left">
            <span class="mini-ic">
              <component :is="tileIcon(c.categoryCode)" :size="19" weight="duotone" />
            </span>
            <strong>{{ c.categoryName }}</strong>
          </span>
          <span class="extra-price num-tabular">{{ calcCoins(c) }} 币</span>
        </button>
      </div>
    </section>

    <!-- Step 2: Clean Tactile Confirmation Sheet -->
    <section v-if="selectedCategory" class="confirm-sheet reveal-item">
      <div class="confirm-head">
        <div class="confirm-title-row">
          <h2 class="section-title">预约 {{ selectedCategory.categoryName }}</h2>
          <span class="est-pill num-tabular">约 {{ calcCoins(selectedCategory) }} 币</span>
        </div>
        <p class="info-line">系统将优先消耗当月公益补贴，不足部分再从时间币账户扣除。</p>
      </div>

      <van-field v-model="remark" label="备注说明" placeholder="例如：少盐少油，或上午 9 点陪诊" class="clean-field" />

      <div class="urgency-block">
        <span class="urg-lbl">紧急程度</span>
        <div class="urg-pills">
          <button
            type="button"
            class="urg-pill"
            :class="{ active: urgencyLevel === 'NORMAL' }"
            @click="urgencyLevel = 'NORMAL'"
          >
            常规上门
          </button>
          <button
            type="button"
            class="urg-pill is-urgent"
            :class="{ active: urgencyLevel === 'URGENT' }"
            @click="urgencyLevel = 'URGENT'"
          >
            紧急加急
          </button>
        </div>
      </div>

      <van-button type="primary" block :loading="submitting" class="confirm-btn" @click="submitOrder">
        确认预约上门
      </van-button>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { useRouter } from 'vue-router'
import {
  PhBowlFood,
  PhBroom,
  PhCheckCircle,
  PhHandHeart,
  PhShieldCheck,
  PhShoppingBag,
  PhStethoscope,
  PhWrench
} from '@phosphor-icons/vue'
import { elderApi, orderApi, systemApi, timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'
import { getServiceVisual, timeGreeting } from '@/utils/serviceMeta'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const care = useElderCareStore()
const router = useRouter()
const { staggerReveal, tweenNumbers, springTap } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const greeting = timeGreeting()
const shortName = computed(() => String(auth.user?.realName || '邻居').replace(/\(.*?\)/g, ''))
const categories = ref<any[]>([])
const selectedCategory = ref<any>(null)
const targetElders = ref<any[]>([])
const selectedElderId = ref<number | undefined>(undefined)
const accountSummary = ref<any>(null)
const animBal = reactive({ subsidy: 0, coins: 0 })
const remark = ref('')
const urgencyLevel = ref('NORMAL')
const submitting = ref(false)

const shortcutCategories = computed(() => categories.value.filter((c) => c.isHomeShortcut === 1))
const extraCategories = computed(() => categories.value.filter((c) => c.isHomeShortcut !== 1))

function calcCoins(c: any) {
  return (Number(c.baseHours || 1) * Number(c.difficultyFactor || 1) * 10).toFixed(0)
}

function tileIcon(code: string) {
  const k = String(code || '').toUpperCase()
  if (k.includes('MEAL')) return PhBowlFood
  if (k.includes('MED') || k.includes('ESCORT')) return PhStethoscope
  if (k.includes('CLEAN')) return PhBroom
  if (k.includes('SHOP') || k.includes('BUY')) return PhShoppingBag
  if (k.includes('REPAIR')) return PhWrench
  return PhHandHeart
}

function tileTone(code: string) {
  const k = String(code || '').toUpperCase()
  if (k.includes('MEAL')) return 'tone-amber'
  if (k.includes('MED') || k.includes('ESCORT')) return 'tone-blue'
  if (k.includes('CLEAN')) return 'tone-emerald'
  if (k.includes('SHOP') || k.includes('BUY')) return 'tone-indigo'
  return 'tone-blue'
}

function selectElder(id: number, ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
  selectedElderId.value = id
}

function pickCategory(c: any, ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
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
  if (accountSummary.value) {
    tweenNumbers(animBal, {
      subsidy: Number(accountSummary.value.monthlySubsidyBalance ?? 0),
      coins: Number(accountSummary.value.timeCoinBalance ?? 0)
    })
  }
  if (shortcutCategories.value.length) selectedCategory.value = shortcutCategories.value[0]

  if (auth.isFamily) {
    const bRes: any = await elderApi.myBoundElders()
    targetElders.value = (bRes.data || [])
      .filter((b: any) => b.bindStatus === 'APPROVED' && b.elder)
      .map((b: any) => b.elder)
    if (targetElders.value.length) selectedElderId.value = targetElders.value[0].id
  } else if (auth.canAccessAdmin) {
    const scopedGridId = auth.isGridWorker && !auth.isAdmin ? auth.user?.gridId : undefined
    const eRes: any = await elderApi.list({ pageNum: 1, pageSize: 20, gridId: scopedGridId })
    targetElders.value = eRes.data?.records || []
    if (targetElders.value.length) selectedElderId.value = targetElders.value[0].id
  }

  await nextTick()
  staggerReveal(pageRef.value, '.reveal-item', { y: 12, duration: 0.45, stagger: 0.06 })
})
</script>

<style scoped>
.m-home {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.greeting-hero {
  background: linear-gradient(135deg, #13295c 0%, #1e40af 100%);
  color: #ffffff;
  border-radius: 16px;
  padding: 18px 18px 0;
  overflow: hidden;
  box-shadow: 0 10px 26px rgba(30, 64, 175, 0.22);
}

.hero-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  font-size: 12px;
  font-weight: 600;
  color: #dbeafe;
}

.hero-greet {
  margin: 10px 0 0;
  font-size: 23px;
  font-weight: 800;
  letter-spacing: -0.025em;
  line-height: 1.2;
}

.hero-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.78);
}

.balance-strip {
  margin: 16px -18px 0;
  background: rgba(15, 23, 42, 0.24);
  border-top: 1px solid rgba(255, 255, 255, 0.12);
  display: grid;
  grid-template-columns: 1fr 1px 1fr;
  align-items: center;
}

.b-divider {
  height: 30px;
  background: rgba(255, 255, 255, 0.16);
}

.b-col {
  padding: 13px 18px;
}

.b-col span {
  display: block;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.74);
}

.b-col strong {
  display: block;
  margin-top: 3px;
  font-size: 23px;
  font-weight: 800;
  color: #ffffff;
  line-height: 1.1;
}

.b-col strong small {
  font-size: 12.5px;
  font-weight: 500;
  color: #fde68a;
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
  border: 1.5px solid var(--line);
  border-radius: 12px;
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
  font-size: 12.5px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.elder-option.active {
  border-color: #1e40af;
  background: #eff6ff;
}

.elder-option.active strong {
  color: #1e40af;
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 11px;
}

.service-tile {
  appearance: none;
  font-family: inherit;
  text-align: left;
  min-width: 0;
  width: 100%;
  background: var(--bg-surface);
  border: 1.5px solid var(--line);
  border-radius: 15px;
  padding: 15px 14px;
  display: flex;
  flex-direction: column;
  gap: 5px;
  cursor: pointer;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
  transition: border-color 160ms var(--ease-out), background-color 160ms var(--ease-out), box-shadow 160ms var(--ease-out);
}

.tile-top-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}

.sc-icon-box {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.tone-amber .sc-icon-box {
  background: #fffbeb;
  color: #d97706;
}
.tone-blue .sc-icon-box {
  background: #eff6ff;
  color: #1e40af;
}
.tone-emerald .sc-icon-box {
  background: #ecfdf5;
  color: #059669;
}
.tone-indigo .sc-icon-box {
  background: #eef2ff;
  color: #4f46e5;
}

.picked-check {
  color: #1e40af;
  display: inline-flex;
}

.service-tile.active {
  border-color: #1e40af;
  background: #f8fbff;
  box-shadow: 0 6px 18px rgba(30, 64, 175, 0.12);
}

.sc-name {
  font-size: 16.5px;
  font-weight: 700;
  color: var(--ink-primary);
}

.service-tile.active .sc-name {
  color: #1e40af;
}

.sc-tag {
  font-size: 12.5px;
  color: var(--ink-secondary);
}

.sc-meta {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-muted);
  margin-top: 2px;
}

.extra-list {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 13px;
  overflow: hidden;
}

.extra-row {
  appearance: none;
  width: 100%;
  border: none;
  border-bottom: 1px solid var(--line);
  background: transparent;
  padding: 13px 15px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-family: inherit;
  cursor: pointer;
}

.extra-row:last-child {
  border-bottom: none;
}

.extra-row.active {
  background: #eff6ff;
}

.extra-left {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--ink-primary);
}

.mini-ic {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: #eff6ff;
  color: #1e40af;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.extra-price {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e40af;
}

.confirm-sheet {
  background: var(--bg-surface);
  border: 1.5px solid rgba(30, 64, 175, 0.22);
  border-radius: 16px;
  padding: 16px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.05);
}

.confirm-head {
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 8px;
}

.confirm-title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.est-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: #fffbeb;
  color: #b45309;
  font-size: 13px;
  font-weight: 700;
}

.info-line {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--ink-muted);
}

.clean-field {
  padding-left: 0 !important;
  padding-right: 0 !important;
}

.urgency-block {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 10px 0 4px;
}

.urg-lbl {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.urg-pills {
  display: flex;
  gap: 8px;
}

.urg-pill {
  appearance: none;
  font-family: inherit;
  border: 1.5px solid var(--line-strong);
  background: #ffffff;
  color: var(--ink-secondary);
  font-size: 13.5px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 999px;
  cursor: pointer;
}

.urg-pill.active {
  border-color: #1e40af;
  background: #eff6ff;
  color: #1e40af;
}

.urg-pill.is-urgent.active {
  border-color: #dc2626;
  background: #fef2f2;
  color: #dc2626;
}

.confirm-btn {
  margin-top: 14px;
  height: 48px;
  border-radius: 12px;
  font-size: 15.5px;
  font-weight: 700;
}

.hint {
  margin: 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}
</style>
