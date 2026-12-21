<template>
  <div ref="pageRef" class="tb-page">
    <!-- Deep Civic Navy + Warm Gold Electronic Passbook -->
    <section class="tb-passbook num-tabular reveal-item">
      <div class="tb-head-row">
        <span class="tb-title"><PhWallet :size="16" weight="duotone" />时邻时间银行 · 信用存折</span>
        <span class="tb-tag">一户一账本</span>
      </div>

      <div class="tb-metrics">
        <div>
          <div class="m-val is-gold">{{ animPass.coins }}</div>
          <div class="m-lab">可用时间币</div>
        </div>
        <div>
          <div class="m-val">{{ animPass.subsidy }}</div>
          <div class="m-lab">当月补贴</div>
        </div>
        <div>
          <div class="m-val">{{ animPass.hours.toFixed(1) }}<small>h</small></div>
          <div class="m-lab">荣誉工时</div>
        </div>
      </div>

      <div class="tb-frozen">
        服务中暂扣：补贴 {{ account.frozenSubsidy ?? 0 }} 币 · 时间币 {{ account.frozenCoin ?? 0 }} 币
      </div>
    </section>

    <!-- Tab Switcher -->
    <div class="segmented-control tb-seg reveal-item" role="tablist">
      <button
        v-if="auth.isFamily || auth.isVolunteer"
        type="button"
        :class="{ active: activeTab === 'transfer' }"
        @click="switchTab('transfer')"
      >
        亲情转赠
      </button>
      <button type="button" :class="{ active: activeTab === 'mall' }" @click="switchTab('mall')">爱心驿站</button>
      <button type="button" :class="{ active: activeTab === 'ledgers' }" @click="switchTab('ledgers')">收支明细</button>
    </div>

    <!-- Tab 1: Family Transfer with Quick Amount Chips -->
    <section v-if="activeTab === 'transfer'" class="sheet-card reveal-item">
      <p v-if="!boundElders.length" class="hint">
        请先在“我的”页完成与父母档案的亲情绑定，即可实时转赠时间币，不扣减您的荣誉工时。
      </p>
      <template v-else>
        <div class="sub-head">选择受赠长辈</div>
        <div class="pick-list">
          <button
            v-for="e in boundElders"
            :key="e.id"
            type="button"
            class="pick-elder"
            :class="{ active: transferForm.targetElderId === e.id }"
            @click="transferForm.targetElderId = e.id"
          >
            <div>
              <strong>{{ e.name }}</strong>
              <span class="meta num-tabular">当前余额 {{ e.timeCoinBalance ?? 0 }} 币</span>
            </div>
            <span class="pick-mark">{{ transferForm.targetElderId === e.id ? '已选' : '' }}</span>
          </button>
        </div>

        <div class="quick-chips">
          <span class="qc-lbl">快捷额：</span>
          <button
            v-for="amt in ['10', '20', '50']"
            :key="amt"
            type="button"
            class="qc-btn num-tabular"
            :class="{ active: transferForm.amount === amt }"
            @click="pickAmount(amt, $event)"
          >
            {{ amt }} 币
          </button>
        </div>

        <van-field v-model="transferForm.amount" type="number" label="转赠时间币" placeholder="输入转赠数量" class="clean-field" />
        <van-field v-model="transferForm.remark" label="亲情留言" placeholder="给爸妈的留言" class="clean-field" />
        <van-button type="primary" block class="primary-action" @click="doTransfer">立即转赠至长辈账户</van-button>
      </template>
    </section>

    <!-- Tab 2: Community Charity Mall + Perforated Voucher Tickets -->
    <section v-else-if="activeTab === 'mall'" ref="mallRef" class="mall-wrap">
      <div class="mall-list">
        <article v-for="it in mallItems" :key="it.id" class="mall-card">
          <span class="mall-icon" :class="catTone(it.category)">
            <component :is="catIcon(it.category)" :size="22" weight="duotone" />
          </span>
          <div class="mall-info">
            <div class="mall-name">{{ it.itemName }}</div>
            <div class="meta">{{ it.description }}</div>
            <div class="mall-price-row num-tabular">
              <strong class="mall-coins">{{ it.requiredCoins }} 币</strong>
              <span class="mall-stock">剩 {{ it.stock }} 件</span>
            </div>
            <div class="stock-bar">
              <div
                class="stock-fill gsap-meter"
                :data-ratio="Math.max(0.08, Math.min(1, Number(it.stock || 0) / 50))"
              ></div>
            </div>
          </div>
          <van-button
            size="small"
            type="primary"
            class="mall-btn"
            :disabled="it.stock <= 0 || coinGap(it) > 0"
            @click="doExchange(it)"
          >
            {{ it.stock <= 0 ? '已兑完' : coinGap(it) > 0 ? `差 ${coinGap(it)} 币` : '兑换' }}
          </van-button>
        </article>
      </div>

      <!-- Perforated Voucher Tickets -->
      <div v-if="myExchanges.length" class="exchange-wrap">
        <div class="sub-head"><PhTicket :size="16" weight="duotone" />我的线下领取核销凭证</div>
        <div class="voucher-list">
          <article v-for="ex in myExchanges" :key="ex.id" class="voucher-ticket">
            <div class="vt-top">
              <strong>{{ ex.itemName }} × {{ ex.quantity }}</strong>
              <span class="status-inline" :class="ex.status === 'VERIFIED' ? 'ok' : 'warn'">
                {{ exchangeStatusLabel(ex.status) }}
              </span>
            </div>
            <div class="vt-tear">
              <span class="notch-l"></span>
              <span class="tear-line"></span>
              <span class="notch-r"></span>
            </div>
            <div class="vt-bottom">
              <div class="vt-code-wrap">
                <span class="vt-code-lbl">凭此 8 位码至社区爱心驿站领取</span>
                <strong class="vt-code num-tabular">{{ ex.verifyCode }}</strong>
              </div>
              <van-button v-if="ex.status === 'PENDING_VERIFY'" size="small" type="danger" plain @click="cancelEx(ex.id)">
                撤单退币
              </van-button>
            </div>
          </article>
        </div>
      </div>
    </section>

    <!-- Tab 3: Immutable Ledger History -->
    <section v-else class="hairline-list reveal-item">
      <div v-for="l in ledgers" :key="l.id" class="ledger-row">
        <div class="ledger-mid">
          <div class="ledger-remark">{{ l.remark || bizTypeLabel(l.bizType) }}</div>
          <div class="meta num-tabular">{{ formatDateTime(l.createdAt) }} · 余额 {{ l.balanceAfter }}</div>
        </div>
        <strong
          class="ledger-amount num-tabular"
          :class="l.direction === 'IN' || l.direction === 'UNFREEZE' ? 'is-in' : 'is-out'"
        >
          {{ l.direction === 'IN' || l.direction === 'UNFREEZE' ? '+' : '-' }}{{ l.amount }}
          <small>{{ assetTypeLabel(l.assetType) }}</small>
        </strong>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import gsap from 'gsap'
import { showSuccessToast, showFailToast } from 'vant'
import { PhBowlFood, PhFirstAidKit, PhTicket, PhWallet } from '@phosphor-icons/vue'
import { elderApi, timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { assetTypeLabel, bizTypeLabel, exchangeStatusLabel, formatDateTime } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const { motionEnabled, staggerReveal, tweenNumbers, animateBars, springTap } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const mallRef = ref<HTMLElement | null>(null)

const activeTab = ref(auth.isFamily || auth.isVolunteer ? 'transfer' : 'mall')
const account = ref<any>({})
const animPass = reactive({ coins: 0, subsidy: 0, hours: 0 })
const boundElders = ref<any[]>([])
const mallItems = ref<any[]>([])
const myExchanges = ref<any[]>([])
const ledgers = ref<any[]>([])

const transferForm = reactive({ targetElderId: 0, amount: '20', remark: '子女志愿赚币亲情转赠' })

function catIcon(cat: string) {
  if (cat?.includes('健康') || cat?.includes('器材')) return PhFirstAidKit
  if (cat?.includes('券') || cat?.includes('服务')) return PhTicket
  return PhBowlFood
}

function catTone(cat: string) {
  if (cat?.includes('健康') || cat?.includes('器材')) return 'is-emerald'
  if (cat?.includes('券') || cat?.includes('服务')) return 'is-indigo'
  return 'is-amber'
}

function coinGap(item: any): number {
  const bal = Number(account.value?.timeCoinBalance || 0)
  const req = Number(item?.requiredCoins || 0)
  return req > bal ? Math.ceil(req - bal) : 0
}

function pickAmount(amt: string, ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
  transferForm.amount = amt
}

async function switchTab(tab: string) {
  activeTab.value = tab
  if (tab === 'mall') {
    await nextTick()
    staggerReveal(mallRef.value, '.mall-card, .voucher-ticket', { y: 10, duration: 0.38, stagger: 0.045 })
    animateBars(mallRef.value, '.gsap-meter')
  }
}

async function loadAll() {
  const [acRes, mRes, exRes, lRes]: any = await Promise.all([
    timebankApi.getAccount(),
    timebankApi.listMallItems(),
    timebankApi.myExchanges({ pageNum: 1, pageSize: 20 }),
    timebankApi.listLedgers({ pageNum: 1, pageSize: 30 })
  ])
  account.value = acRes.data || {}
  mallItems.value = mRes.data || []
  myExchanges.value = exRes.data?.records || []
  ledgers.value = lRes.data?.records || []

  tweenNumbers(animPass, {
    coins: Number(account.value.timeCoinBalance ?? 0),
    subsidy: Number(account.value.monthlySubsidyBalance ?? 0)
  })
  const targetHours = Number(account.value.totalVolunteerHours ?? 0)
  if (!motionEnabled.value || document.documentElement.getAttribute('data-theme') === 'elder-care') {
    animPass.hours = targetHours
  } else {
    gsap.to(animPass, { hours: targetHours, duration: 0.72, ease: 'power2.out', overwrite: 'auto' })
  }

  if (auth.isFamily || auth.isVolunteer) {
    const bRes: any = await elderApi.myBoundElders()
    boundElders.value = (bRes.data || [])
      .filter((b: any) => b.bindStatus === 'APPROVED' && b.elder)
      .map((b: any) => b.elder)
    if (boundElders.value.length && !transferForm.targetElderId) {
      transferForm.targetElderId = boundElders.value[0].id
    }
  }
}

async function doTransfer() {
  const amt = Number(transferForm.amount)
  if (!transferForm.targetElderId || isNaN(amt) || amt <= 0) {
    showFailToast('请选择父母并输入大于 0 的转赠数量')
    return
  }
  try {
    await timebankApi.transfer({
      targetElderId: transferForm.targetElderId,
      amount: amt,
      remark: transferForm.remark
    })
    showSuccessToast('亲情转赠成功，父母账户已到账')
    loadAll()
  } catch {}
}

async function doExchange(item: any) {
  try {
    const res: any = await timebankApi.exchange({ itemId: item.id, quantity: 1 })
    showSuccessToast(`兑换成功，核销码 ${res.data.verifyCode}`)
    loadAll()
  } catch {}
}

async function cancelEx(id: number) {
  try {
    await timebankApi.cancelExchange(id)
    showSuccessToast('已撤单退币并回补库存')
    loadAll()
  } catch {}
}

onMounted(async () => {
  await loadAll()
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-item', { y: 12, duration: 0.44, stagger: 0.06 })
  if (activeTab.value === 'mall') {
    animateBars(mallRef.value, '.gsap-meter')
  }
})
</script>

<style scoped>
.tb-page {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

/* Deep Civic Navy + Warm Gold Electronic Passbook */
.tb-passbook {
  position: relative;
  overflow: hidden;
  background: linear-gradient(135deg, #13295c 0%, #1e40af 62%, #1d4ed8 100%);
  color: #ffffff;
  border-radius: 18px;
  padding: 20px 18px 16px;
  box-shadow: 0 12px 28px rgba(30, 64, 175, 0.28);
}

.tb-passbook::after {
  content: '';
  position: absolute;
  top: -35%;
  right: -12%;
  width: 190px;
  height: 190px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(251, 191, 36, 0.22) 0%, rgba(251, 191, 36, 0) 70%);
  pointer-events: none;
}

.tb-head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.tb-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 700;
  color: #dbeafe;
}

.tb-tag {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  color: #fde68a;
}

.tb-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  position: relative;
  z-index: 1;
}

.m-val {
  font-size: 27px;
  font-weight: 800;
  letter-spacing: -0.025em;
  color: #ffffff;
  line-height: 1.1;
}

.m-val.is-gold {
  color: #fde68a;
}

.m-val small {
  font-size: 14px;
  margin-left: 2px;
}

.m-lab {
  font-size: 12.5px;
  color: rgba(219, 234, 254, 0.85);
  margin-top: 4px;
}

.tb-frozen {
  font-size: 12.5px;
  color: rgba(219, 234, 254, 0.82);
  margin-top: 15px;
  padding-top: 11px;
  border-top: 1px solid rgba(255, 255, 255, 0.15);
}

.tb-seg {
  width: 100%;
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
}

.sheet-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 15px;
  padding: 16px;
}

.sub-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14.5px;
  font-weight: 700;
  color: var(--ink-primary);
  margin-bottom: 10px;
}

.pick-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.pick-elder {
  appearance: none;
  font-family: inherit;
  text-align: left;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 11px 14px;
  border-radius: 11px;
  border: 1.5px solid var(--line);
  background: var(--bg-page);
  cursor: pointer;
}

.pick-elder strong {
  display: block;
  font-size: 15px;
  color: var(--ink-primary);
}

.pick-elder.active {
  border-color: #1e40af;
  background: #eff6ff;
}

.pick-mark {
  font-size: 12.5px;
  font-weight: 700;
  color: #1e40af;
}

.quick-chips {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.qc-lbl {
  font-size: 13px;
  color: var(--ink-muted);
}

.qc-btn {
  appearance: none;
  font-family: inherit;
  border: 1px solid var(--line-strong);
  background: #f8fafc;
  color: var(--ink-primary);
  font-size: 13px;
  font-weight: 700;
  padding: 5px 12px;
  border-radius: 999px;
  cursor: pointer;
}

.qc-btn.active {
  border-color: #1e40af;
  background: #eff6ff;
  color: #1e40af;
}

.clean-field {
  padding-left: 0 !important;
  padding-right: 0 !important;
}

.primary-action {
  margin-top: 12px;
  height: 46px;
  border-radius: 11px;
  font-weight: 700;
}

.mall-wrap {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.mall-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.mall-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 13px 14px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.mall-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.mall-icon.is-amber {
  background: #fffbeb;
  color: #d97706;
}
.mall-icon.is-emerald {
  background: #ecfdf5;
  color: #059669;
}
.mall-icon.is-indigo {
  background: #eef2ff;
  color: #4f46e5;
}

.mall-info {
  flex: 1;
  min-width: 0;
}

.mall-name {
  font-weight: 700;
  font-size: 15px;
  color: var(--ink-primary);
}

.mall-price-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 5px;
}

.mall-coins {
  color: #d97706;
  font-size: 14.5px;
}

.mall-stock {
  font-size: 12px;
  color: var(--ink-muted);
}

.stock-bar {
  margin-top: 5px;
  height: 5px;
  border-radius: 999px;
  background: #e2e8f0;
  overflow: hidden;
  max-width: 140px;
}

.stock-fill {
  height: 100%;
  width: 100%;
  border-radius: 999px;
  background: #1e40af;
  transform-origin: left center;
}

.mall-btn {
  flex-shrink: 0;
  border-radius: 9px;
  font-weight: 600;
}

/* Perforated Voucher Tickets */
.voucher-list {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.voucher-ticket {
  background: #ffffff;
  border: 1px solid #bfdbfe;
  border-radius: 14px;
  overflow: hidden;
  box-shadow: 0 4px 14px rgba(30, 64, 175, 0.06);
}

.vt-top {
  padding: 13px 16px 10px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.vt-tear {
  position: relative;
  display: flex;
  align-items: center;
  height: 16px;
}

.tear-line {
  width: 100%;
  border-top: 1.5px dashed #cbd5e1;
}

.notch-l,
.notch-r {
  position: absolute;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--bg-page);
  border: 1px solid #bfdbfe;
}

.notch-l {
  left: -9px;
}
.notch-r {
  right: -9px;
}

.vt-bottom {
  padding: 10px 16px 14px;
  background: #f8fbff;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.vt-code-lbl {
  display: block;
  font-size: 11.5px;
  color: var(--ink-muted);
}

.vt-code {
  display: block;
  margin-top: 2px;
  font-size: 20px;
  font-weight: 800;
  color: #1e40af;
  letter-spacing: 0.1em;
}

.hairline-list {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  overflow: hidden;
}

.ledger-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 16px;
  border-bottom: 1px solid var(--line);
}

.ledger-row:last-child {
  border-bottom: none;
}

.ledger-mid {
  flex: 1;
  min-width: 0;
}

.ledger-remark {
  font-weight: 600;
  font-size: 14.5px;
  color: var(--ink-primary);
}

.ledger-amount {
  flex-shrink: 0;
  white-space: nowrap;
  text-align: right;
  font-size: 16px;
}

.ledger-amount.is-in {
  color: #059669;
}
.ledger-amount.is-out {
  color: var(--ink-primary);
}

.ledger-amount small {
  display: block;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--ink-muted);
}

.meta {
  font-size: var(--text-sm);
  color: var(--ink-muted);
  margin-top: 2px;
}

.hint {
  margin: 0;
  font-size: var(--text-body);
  color: var(--ink-secondary);
}
</style>
