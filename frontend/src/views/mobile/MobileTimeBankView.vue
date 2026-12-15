<template>
  <div class="tb-page">
    <!-- Minimalist Obsidian-Alpine Wallet Passbook (zero cheesy glow orb, zero decorative chip) -->
    <section class="tb-passbook num-tabular">
      <div class="tb-title">时间银行个人存折</div>
      <div class="tb-metrics">
        <div>
          <div class="m-val">{{ account.timeCoinBalance ?? 0 }}</div>
          <div class="m-lab">可用时间币</div>
        </div>
        <div>
          <div class="m-val">{{ account.monthlySubsidyBalance ?? 0 }}</div>
          <div class="m-lab">当月补贴</div>
        </div>
        <div>
          <div class="m-val">{{ account.totalVolunteerHours ?? 0 }}h</div>
          <div class="m-lab">荣誉工时</div>
        </div>
      </div>
      <div class="tb-frozen">
        服务中暂扣：补贴 {{ account.frozenSubsidy ?? 0 }} 币 · 时间币 {{ account.frozenCoin ?? 0 }} 币
      </div>
    </section>

    <!-- Clean Connected Tab Switcher -->
    <div class="segmented-control tb-seg" role="tablist">
      <button
        v-if="auth.isFamily || auth.isVolunteer"
        type="button"
        :class="{ active: activeTab === 'transfer' }"
        @click="activeTab = 'transfer'"
      >
        亲情转赠
      </button>
      <button type="button" :class="{ active: activeTab === 'mall' }" @click="activeTab = 'mall'">爱心驿站</button>
      <button type="button" :class="{ active: activeTab === 'ledgers' }" @click="activeTab = 'ledgers'">收支明细</button>
    </div>

    <!-- Tab 1: Family Transfer -->
    <section v-if="activeTab === 'transfer'" class="sheet-card">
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
        <van-field v-model="transferForm.amount" type="number" label="转赠时间币" placeholder="输入转赠数量" />
        <van-field v-model="transferForm.remark" label="亲情留言" placeholder="给爸妈的留言" />
        <van-button type="primary" block class="primary-action" @click="doTransfer">立即转赠</van-button>
      </template>
    </section>

    <!-- Tab 2: Community Charity Mall -->
    <section v-else-if="activeTab === 'mall'" class="mall-wrap">
      <div class="hairline-list">
        <div v-for="it in mallItems" :key="it.id" class="mall-row">
          <span class="mall-icon" v-html="getMallVisual(it.category).svg"></span>
          <div class="mall-info">
            <div class="mall-name">{{ it.itemName }}</div>
            <div class="meta">{{ it.description }}</div>
            <div class="mall-price num-tabular">{{ it.requiredCoins }} 币 · 剩 {{ it.stock }} 件</div>
          </div>
          <van-button
            size="small"
            type="primary"
            class="mall-btn"
            :disabled="it.stock <= 0 || coinGap(it) > 0"
            @click="doExchange(it)"
          >
            {{ it.stock <= 0 ? '已兑完' : (coinGap(it) > 0 ? `差 ${coinGap(it)} 币` : '兑换') }}
          </van-button>
        </div>
      </div>

      <div v-if="myExchanges.length" class="exchange-wrap">
        <div class="sub-head">我的领取核销码</div>
        <div class="hairline-list">
          <div v-for="ex in myExchanges" :key="ex.id" class="ex-row">
            <div class="row-top">
              <strong>{{ ex.itemName }} × {{ ex.quantity }}</strong>
              <span class="status-inline" :class="ex.status === 'VERIFIED' ? 'ok' : 'warn'">
                {{ exchangeStatusLabel(ex.status) }}
              </span>
            </div>
            <div class="verify-code num-tabular">核销码：{{ ex.verifyCode }}</div>
            <van-button v-if="ex.status === 'PENDING_VERIFY'" size="small" type="danger" plain @click="cancelEx(ex.id)">
              撤单退币
            </van-button>
          </div>
        </div>
      </div>
    </section>

    <!-- Tab 3: Immutable Ledger History -->
    <section v-else class="hairline-list">
      <div v-for="l in ledgers" :key="l.id" class="ledger-row">
        <div class="ledger-mid">
          <div class="ledger-remark">{{ l.remark || bizTypeLabel(l.bizType) }}</div>
          <div class="meta num-tabular">{{ formatDateTime(l.createdAt) }} · 余额 {{ l.balanceAfter }}</div>
        </div>
        <strong
          class="ledger-amount num-tabular"
          :style="{ color: l.direction === 'IN' || l.direction === 'UNFREEZE' ? 'var(--status-ok)' : 'var(--ink-primary)' }"
        >
          {{ l.direction === 'IN' || l.direction === 'UNFREEZE' ? '+' : '-' }}{{ l.amount }}
          <small>{{ assetTypeLabel(l.assetType) }}</small>
        </strong>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { elderApi, timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { assetTypeLabel, bizTypeLabel, exchangeStatusLabel, formatDateTime } from '@/utils/formatters'
import { getMallVisual } from '@/utils/serviceMeta'

const auth = useAuthStore()
const activeTab = ref(auth.isFamily || auth.isVolunteer ? 'transfer' : 'mall')
const account = ref<any>({})
const boundElders = ref<any[]>([])
const mallItems = ref<any[]>([])
const myExchanges = ref<any[]>([])
const ledgers = ref<any[]>([])

const transferForm = reactive({ targetElderId: 0, amount: '20', remark: '子女志愿赚币亲情转赠' })

function coinGap(item: any): number {
  const bal = Number(account.value?.timeCoinBalance || 0)
  const req = Number(item?.requiredCoins || 0)
  return req > bal ? Math.ceil(req - bal) : 0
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

onMounted(loadAll)
</script>

<style scoped>
.tb-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tb-passbook {
  background: #0e1816;
  color: #f4f7f6;
  border-radius: 16px;
  padding: 20px 18px 16px;
}

.tb-title {
  font-size: 14px;
  font-weight: 600;
  color: #9bb0aa;
  margin-bottom: 16px;
}

.tb-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.m-val {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.025em;
  color: #ffffff;
  line-height: 1.1;
}

.m-lab {
  font-size: 13px;
  color: #9bb0aa;
  margin-top: 4px;
}

.tb-frozen {
  font-size: 13px;
  color: #9bb0aa;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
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
  border-radius: 14px;
  padding: 16px;
}

.sub-head {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--ink-primary);
  margin-bottom: 10px;
}

.pick-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 10px;
}

.pick-elder {
  appearance: none;
  font-family: inherit;
  text-align: left;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 11px 14px;
  border-radius: 10px;
  border: 1px solid var(--line);
  background: var(--bg-page);
  cursor: pointer;
}

.pick-elder strong {
  display: block;
  font-size: 15px;
  color: var(--ink-primary);
}

.pick-elder.active {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.pick-mark {
  font-size: 13px;
  font-weight: 600;
  color: var(--accent);
}

.primary-action {
  margin-top: 12px;
  height: 44px;
  border-radius: 10px;
  font-weight: 600;
}

.mall-wrap {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.hairline-list {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  overflow: hidden;
}

.mall-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--line);
}

.mall-row:last-child {
  border-bottom: none;
}

.mall-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: var(--bg-page);
  color: var(--accent);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 8px;
  flex-shrink: 0;
}

.mall-info {
  flex: 1;
  min-width: 0;
}

.mall-name {
  font-weight: 600;
  font-size: 15px;
  color: var(--ink-primary);
}

.mall-price {
  color: var(--accent);
  font-weight: 600;
  font-size: 13.5px;
  margin-top: 4px;
}

.mall-btn {
  flex-shrink: 0;
  border-radius: 8px;
}

.ex-row {
  padding: 14px 16px;
  border-bottom: 1px solid var(--line);
}

.ex-row:last-child {
  border-bottom: none;
}

.row-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.verify-code {
  font-size: 17px;
  font-weight: 700;
  color: var(--accent);
  margin: 8px 0;
  letter-spacing: 0.08em;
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

.ledger-amount small {
  display: block;
  font-size: 12px;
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
