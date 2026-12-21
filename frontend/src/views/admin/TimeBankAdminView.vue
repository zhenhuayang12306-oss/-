<template>
  <div ref="pageRef" class="tb-admin-page">
    <!-- Financial Bento KPI Strip（可点击切换对应页签；无权限卡保持纯静态展示） -->
    <div class="tb-kpi-grid num-tabular" data-tour="tb-kpi">
      <button
        type="button"
        class="tb-kpi is-clickable reveal-card"
        :class="{ 'is-active': activeTab === 'verify' }"
        @click="switchTab('verify')"
      >
        <div class="kpi-top">
          <span class="kpi-lbl">待线下核销物资单</span>
          <span class="kpi-ic is-amber"><PhQrCode :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.pendingVerify }}<small>笔</small></div>
        <div class="kpi-sub kpi-sub--link">点击进入 8 位核销台 →</div>
      </button>

      <button
        type="button"
        class="tb-kpi is-clickable reveal-card"
        :class="{ 'is-active': activeTab === 'items' }"
        @click="switchTab('items')"
      >
        <div class="kpi-top">
          <span class="kpi-lbl">爱心驿站在架物资</span>
          <span class="kpi-ic is-blue"><PhPackage :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.itemCount }}<small>种</small></div>
        <div class="kpi-sub kpi-sub--link">库存共 {{ animStats.totalStock }} 件 · 点击浏览目录 →</div>
      </button>

      <button
        v-if="auth.isAdmin"
        type="button"
        class="tb-kpi is-clickable reveal-card"
        :class="{ 'is-active': activeTab === 'ledgers' }"
        @click="switchTab('ledgers')"
      >
        <div class="kpi-top">
          <span class="kpi-lbl">不可篡改账务流水</span>
          <span class="kpi-ic is-emerald"><PhCoins :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.ledgerOrExchangeCount }}<small>条</small></div>
        <div class="kpi-sub kpi-sub--link">点击查账与发放补贴 →</div>
      </button>

      <article v-else class="tb-kpi is-static reveal-card">
        <div class="kpi-top">
          <span class="kpi-lbl">累计兑换核销记录</span>
          <span class="kpi-ic is-emerald"><PhCoins :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.ledgerOrExchangeCount }}<small>条</small></div>
        <div class="kpi-sub">网格员线下核销台账统计（仅展示）</div>
      </article>
    </div>

    <!-- Main Sheet -->
    <section class="workspace-sheet reveal-card">
      <div class="workspace-head">
        <div>
          <h1 class="workspace-title">{{ auth.isAdmin ? '时间银行与爱心驿站管理' : '爱心驿站线下核销台' }}</h1>
          <p class="workspace-desc">
            {{
              auth.isAdmin
                ? '集中处理居民 8 位物资核销码、驿站物资库存补货、困难公益补贴定向发放与全量账务审计'
                : '网格员专属线下服务窗口：核验居民 8 位兑换核销码并发放实物，补贴与改价由居委会管理员统筹'
            }}
          </p>
        </div>
        <div class="segmented-control" role="tablist" aria-label="时间银行功能切换" data-tour="tb-tabs">
          <button type="button" :class="{ active: activeTab === 'verify' }" @click="switchTab('verify')">爱心驿站核销台</button>
          <button type="button" :class="{ active: activeTab === 'items' }" @click="switchTab('items')">驿站物资目录</button>
          <button v-if="auth.isAdmin" type="button" :class="{ active: activeTab === 'ledgers' }" @click="switchTab('ledgers')">
            补贴与账务流水
          </button>
        </div>
      </div>

      <!-- Tab 1: 8-Char Verify Cabin + Exchanges -->
      <div v-if="activeTab === 'verify'" class="tab-panel">
        <div class="verify-cabin" data-tour="tb-cabin">
          <div class="cabin-info">
            <span class="cabin-badge"><PhQrCode :size="15" weight="duotone" />线下实物发放核验舱</span>
            <h2>输入居民 8 位核销码快速核销</h2>
            <p>核销成功后自动锁定单据并记录核验时间；点击下方表格中待核销码可一键填入。</p>
          </div>
          <div class="cabin-input-wrap">
            <input
              v-model="verifyCode"
              type="text"
              maxlength="16"
              placeholder="输入 8 位核销码（如 DEMO8888）"
              class="cabin-code-input num-tabular"
              @keyup.enter="doVerify"
            />
            <button type="button" class="cabin-submit-btn" @click="doVerify">
              <PhCheckCircle :size="17" weight="bold" />确认核销发放
            </button>
          </div>
        </div>

        <el-table :data="exchanges" class="modern-table" style="width: 100%">
          <el-table-column prop="exchangeNo" label="兑换单号" min-width="165" show-overflow-tooltip />
          <el-table-column prop="itemName" label="兑换物资" min-width="175" show-overflow-tooltip />
          <el-table-column label="数量与耗币" width="135">
            <template #default="{ row }">
              <span class="num-tabular">{{ row.quantity }} 件 · <b>{{ row.totalCoins }} 币</b></span>
            </template>
          </el-table-column>
          <el-table-column label="8 位核销码" width="145">
            <template #default="{ row }">
              <button
                v-if="row.status === 'PENDING_VERIFY'"
                type="button"
                class="code-chip-btn num-tabular"
                title="点击一键填入上方核验舱"
                @click="verifyCode = row.verifyCode"
              >
                {{ row.verifyCode }}
              </button>
              <strong v-else class="verify-code-plain num-tabular">{{ row.verifyCode }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="核销状态" width="115">
            <template #default="{ row }">
              <span class="status-inline" :class="row.status === 'VERIFIED' ? 'ok' : row.status === 'CANCELLED' ? '' : 'warn'">
                {{ exchangeStatusLabel(row.status) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="兑换时间" width="155">
            <template #default="{ row }">
              <span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- Tab 2: 3-Column Charity Catalog Cards -->
      <div v-else-if="activeTab === 'items'" ref="catalogRef" class="tab-panel catalog-panel">
        <div v-if="auth.isAdmin" class="catalog-top-bar">
          <span class="catalog-hint">所有物资采用数据库乐观锁扣减库存，防止高并发兑换超卖。</span>
          <el-button type="primary" @click="openItemDialog()">
            <PhPlusCircle :size="16" style="margin-right: 5px" />新增爱心物资
          </el-button>
        </div>

        <div class="catalog-grid">
          <article v-for="it in items" :key="it.id" class="catalog-card">
            <div class="cc-head">
              <span class="cc-icon" :class="categoryTone(it.category)">
                <component :is="categoryIcon(it.category)" :size="22" weight="duotone" />
              </span>
              <span class="cc-code num-tabular">{{ it.itemCode }}</span>
              <span class="cc-cat">{{ it.category }}</span>
            </div>

            <h3 class="cc-name">{{ it.itemName }}</h3>
            <p class="cc-desc">{{ it.description || '社区爱心驿站现场凭 8 位核销码领取' }}</p>

            <div class="cc-stock-block num-tabular">
              <div class="cc-stock-top">
                <span>当前库存</span>
                <strong :class="it.stock <= 5 ? 'is-low' : 'is-ok'">{{ it.stock }} 件</strong>
              </div>
              <div class="cc-stock-track">
                <div
                  class="cc-stock-fill gsap-meter"
                  :class="it.stock <= 5 ? 'is-low' : 'is-ok'"
                  :data-ratio="Math.max(0.06, Math.min(1, Number(it.stock || 0) / 50))"
                ></div>
              </div>
            </div>

            <div class="cc-foot">
              <div class="cc-price num-tabular">
                <strong>{{ it.requiredCoins }}</strong><small>时间币</small>
              </div>
              <el-button v-if="auth.isAdmin" size="small" type="primary" plain @click="openItemDialog(it)">
                编辑补货
              </el-button>
              <span v-else class="cc-readonly">居委统筹定价</span>
            </div>
          </article>
        </div>
      </div>

      <!-- Tab 3: Subsidy Grant + Immutable Ledgers (Strict Admin) -->
      <div v-else class="tab-panel">
        <div v-if="auth.isAdmin" class="subsidy-grant-card">
          <div class="sg-title">
            <PhGift :size="18" weight="duotone" />
            <strong>困难高龄老人定向公益补贴发放</strong>
          </div>
          <div class="sg-form">
            <label class="sg-field">
              <span>老人档案 ID</span>
              <el-input-number v-model="subsidyForm.elderId" :min="1" style="width: 115px" />
            </label>
            <label class="sg-field">
              <span>追加补贴（币）</span>
              <el-input-number v-model="subsidyForm.amount" :min="5" :step="10" style="width: 125px" />
            </label>
            <label class="sg-field is-grow">
              <span>发放事由</span>
              <el-input v-model="subsidyForm.remark" placeholder="困难补贴事由" />
            </label>
            <el-button type="primary" @click="grantSubsidy">立即发放并记账</el-button>
          </div>
        </div>

        <el-table :data="ledgers" class="modern-table" style="width: 100%">
          <el-table-column prop="bizNo" label="关联业务单号" min-width="155" show-overflow-tooltip />
          <el-table-column label="业务类型" width="115">
            <template #default="{ row }">
              <span class="biz-tag">{{ bizTypeLabel(row.bizType) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="资产维度" width="95">
            <template #default="{ row }">{{ assetTypeLabel(row.assetType) }}</template>
          </el-table-column>
          <el-table-column label="变动额" width="115">
            <template #default="{ row }">
              <span class="dir-pill num-tabular" :class="dirClass(row.direction)">
                {{ directionLabel(row.direction) }} {{ row.amount }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="余额变化" width="150">
            <template #default="{ row }">
              <span class="num-tabular">{{ row.balanceBefore }} → <b>{{ row.balanceAfter }}</b></span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="流水摘要" min-width="180" show-overflow-tooltip />
          <el-table-column label="记账时间" width="150">
            <template #default="{ row }">
              <span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <!-- 新增/编辑驿站物资弹窗 -->
    <el-dialog v-model="itemDialogVisible" :title="itemForm.id ? '编辑驿站物资与补货' : '新增爱心驿站物资'" width="480px">
      <el-form :model="itemForm" label-width="100px">
        <el-form-item label="物资编码" required><el-input v-model="itemForm.itemCode" placeholder="如 MALL-09" /></el-form-item>
        <el-form-item label="物资名称" required><el-input v-model="itemForm.itemName" /></el-form-item>
        <el-form-item label="分类" required>
          <el-select v-model="itemForm.category" style="width: 100%">
            <el-option label="米面粮油" value="米面粮油" />
            <el-option label="健康器材" value="健康器材" />
            <el-option label="便民服务券" value="便民服务券" />
          </el-select>
        </el-form-item>
        <el-form-item label="所需时间币" required><el-input-number v-model="itemForm.requiredCoins" :min="1" :precision="2" /></el-form-item>
        <el-form-item label="当前库存" required><el-input-number v-model="itemForm.stock" :min="0" /></el-form-item>
        <el-form-item label="领取说明"><el-input v-model="itemForm.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveItem">保存物资</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  PhBowlFood,
  PhCheckCircle,
  PhCoins,
  PhFirstAidKit,
  PhGift,
  PhPackage,
  PhPlusCircle,
  PhQrCode,
  PhTicket
} from '@phosphor-icons/vue'
import { timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { assetTypeLabel, bizTypeLabel, directionLabel, exchangeStatusLabel, formatDateTime } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const { staggerReveal, tweenNumbers, animateBars } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const catalogRef = ref<HTMLElement | null>(null)

const activeTab = ref('verify')
const verifyCode = ref('')
const exchanges = ref<any[]>([])
const items = ref<any[]>([])
const ledgers = ref<any[]>([])
const animStats = reactive({ pendingVerify: 0, itemCount: 0, totalStock: 0, ledgerOrExchangeCount: 0 })

const subsidyForm = reactive({ elderId: 2, amount: 30, remark: '高龄独居困难补贴追加' })

const itemDialogVisible = ref(false)
const itemForm = reactive<any>({
  id: null,
  itemCode: '',
  itemName: '',
  category: '米面粮油',
  requiredCoins: 20,
  stock: 20,
  status: 1,
  description: ''
})

function categoryIcon(cat: string) {
  if (cat?.includes('健康') || cat?.includes('器材')) return PhFirstAidKit
  if (cat?.includes('券') || cat?.includes('服务')) return PhTicket
  return PhBowlFood
}

function categoryTone(cat: string) {
  if (cat?.includes('健康') || cat?.includes('器材')) return 'is-emerald'
  if (cat?.includes('券') || cat?.includes('服务')) return 'is-indigo'
  return 'is-amber'
}

function dirClass(dir: string) {
  if (dir === 'IN' || dir === 'UNFREEZE') return 'is-in'
  if (dir === 'FREEZE') return 'is-freeze'
  return 'is-out'
}

async function switchTab(tab: string) {
  activeTab.value = tab
  if (tab === 'items') {
    await nextTick()
    staggerReveal(catalogRef.value, '.catalog-card', { y: 12, duration: 0.42, stagger: 0.04 })
    animateBars(catalogRef.value, '.gsap-meter')
  }
}

async function loadAll() {
  const reqs: Promise<any>[] = [
    timebankApi.allExchanges({ pageNum: 1, pageSize: 30 }),
    timebankApi.listMallItems(auth.isAdmin)
  ]
  if (auth.isAdmin) {
    reqs.push(timebankApi.listLedgers({ allAccounts: true, pageNum: 1, pageSize: 30 }))
  }
  const [exRes, itRes, ldRes]: any = await Promise.all(reqs)
  exchanges.value = exRes.data?.records || []
  items.value = itRes.data || []
  ledgers.value = ldRes?.data?.records || []

  const pendingVerify = exchanges.value.filter((e) => e.status === 'PENDING_VERIFY').length
  const totalStock = items.value.reduce((acc, it) => acc + Number(it.stock || 0), 0)
  const totalLedgers = Number(ldRes?.data?.total ?? ledgers.value.length)
  const totalExchanges = Number(exRes?.data?.total ?? exchanges.value.length)
  tweenNumbers(animStats, {
    pendingVerify,
    itemCount: items.value.length,
    totalStock,
    ledgerOrExchangeCount: auth.isAdmin ? totalLedgers : totalExchanges
  })
}

async function doVerify() {
  if (!verifyCode.value.trim()) return ElMessage.warning('请输入 8 位核销码')
  await timebankApi.verifyExchange(verifyCode.value.trim())
  ElMessage.success('核销发放成功，实物发放记录已归档')
  verifyCode.value = ''
  loadAll()
}

async function grantSubsidy() {
  await timebankApi.grantSubsidy(subsidyForm)
  ElMessage.success('已发放定向困难公益补贴并写入不可篡改流水')
  loadAll()
}

function openItemDialog(row?: any) {
  if (row) {
    Object.assign(itemForm, { ...row, requiredCoins: Number(row.requiredCoins) })
  } else {
    Object.assign(itemForm, {
      id: null,
      itemCode: 'MALL-09',
      itemName: '',
      category: '米面粮油',
      requiredCoins: 20,
      stock: 20,
      status: 1,
      description: ''
    })
  }
  itemDialogVisible.value = true
}

async function saveItem() {
  if (!itemForm.itemCode || !itemForm.itemName) return ElMessage.warning('请填写物资编码与名称')
  await timebankApi.saveMallItem(itemForm)
  ElMessage.success('驿站物资保存成功')
  itemDialogVisible.value = false
  loadAll()
}

onMounted(async () => {
  await loadAll()
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-card')
})
</script>

<style scoped>
.tb-admin-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.tb-kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.tb-kpi {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px 18px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
}

.tb-kpi.is-clickable {
  cursor: pointer;
  transition: transform 200ms var(--ease-out), border-color 180ms var(--ease-out), box-shadow 200ms var(--ease-out);
}

.tb-kpi.is-clickable:hover {
  transform: translateY(-2px);
  border-color: #1e40af;
  box-shadow: 0 10px 24px rgba(30, 64, 175, 0.09);
}

.tb-kpi.is-clickable.is-active {
  border-color: #1e40af;
  box-shadow: 0 0 0 2px rgba(30, 64, 175, 0.14);
}

.tb-kpi.is-static {
  cursor: default;
}

.kpi-sub--link {
  color: #1e40af !important;
  font-weight: 600;
}

.kpi-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.kpi-lbl {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-muted);
}

.kpi-ic {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.kpi-ic.is-amber {
  background: #fffbeb;
  color: #d97706;
}
.kpi-ic.is-blue {
  background: #eff6ff;
  color: #1e40af;
}
.kpi-ic.is-emerald {
  background: #ecfdf5;
  color: #059669;
}

.kpi-val {
  margin-top: 10px;
  font-size: 28px;
  font-weight: 800;
  color: var(--ink-primary);
  letter-spacing: -0.03em;
  line-height: 1.1;
}

.kpi-val small {
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-muted);
  margin-left: 4px;
}

.kpi-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

/* Verify Cabin */
.verify-cabin {
  margin: 18px 24px;
  padding: 20px 24px;
  border-radius: 14px;
  background: linear-gradient(135deg, #13295c 0%, #1e40af 100%);
  color: #ffffff;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 18px;
}

.cabin-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  font-size: 12px;
  font-weight: 600;
}

.cabin-info h2 {
  margin: 8px 0 4px;
  font-size: 18px;
  font-weight: 700;
}

.cabin-info p {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.78);
}

.cabin-input-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.cabin-code-input {
  width: 300px;
  height: 44px;
  padding: 0 14px;
  border-radius: 10px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.96);
  color: #0f172a;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.08em;
  outline: none;
}

.cabin-code-input::placeholder {
  letter-spacing: 0.01em;
  font-weight: 500;
  font-size: 13.5px;
  color: #64748b;
}

.cabin-code-input:focus {
  border-color: #fbbf24;
  box-shadow: 0 0 0 3px rgba(251, 191, 36, 0.25);
}

.cabin-submit-btn {
  appearance: none;
  border: none;
  height: 44px;
  padding: 0 18px;
  border-radius: 10px;
  background: #f59e0b;
  color: #ffffff;
  font-family: inherit;
  font-size: 14px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), transform 150ms var(--ease-out);
}

.cabin-submit-btn:hover {
  background: #d97706;
  transform: translateY(-1px);
}

.code-chip-btn {
  appearance: none;
  border: 1px dashed #1e40af;
  background: #eff6ff;
  color: #1e40af;
  font-family: inherit;
  font-weight: 700;
  font-size: 13px;
  letter-spacing: 0.06em;
  padding: 3px 10px;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 140ms var(--ease-out);
}

.code-chip-btn:hover {
  background: #dbeafe;
}

.verify-code-plain {
  color: var(--ink-muted);
  letter-spacing: 0.06em;
}

/* Catalog Grid */
.catalog-panel {
  padding: 18px 24px 26px;
}

.catalog-top-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.catalog-hint {
  font-size: 13px;
  color: var(--ink-muted);
}

.catalog-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.catalog-card {
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  cursor: default;
}

.cc-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cc-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.cc-icon.is-amber {
  background: #fffbeb;
  color: #d97706;
}
.cc-icon.is-emerald {
  background: #ecfdf5;
  color: #059669;
}
.cc-icon.is-indigo {
  background: #eef2ff;
  color: #4f46e5;
}

.cc-code {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-muted);
  background: #f1f5f9;
  padding: 2px 7px;
  border-radius: 5px;
}

.cc-cat {
  margin-left: auto;
  font-size: 12px;
  font-weight: 600;
  color: #1e40af;
  background: #eff6ff;
  padding: 2px 8px;
  border-radius: 999px;
}

.cc-name {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--ink-primary);
}

.cc-desc {
  margin: 0;
  font-size: 13px;
  color: var(--ink-muted);
  line-height: 1.45;
  min-height: 38px;
}

.cc-stock-top {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--ink-muted);
  margin-bottom: 5px;
}

.cc-stock-top strong.is-ok {
  color: #059669;
}
.cc-stock-top strong.is-low {
  color: #dc2626;
}

.cc-stock-track {
  height: 6px;
  border-radius: 999px;
  background: #e2e8f0;
  overflow: hidden;
}

.cc-stock-fill {
  height: 100%;
  width: 100%;
  border-radius: 999px;
  transform-origin: left center;
}

.cc-stock-fill.is-ok {
  background: #059669;
}
.cc-stock-fill.is-low {
  background: #dc2626;
}

.cc-foot {
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px solid var(--line);
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.cc-price strong {
  font-size: 20px;
  font-weight: 800;
  color: #d97706;
}

.cc-price small {
  font-size: 12px;
  color: var(--ink-muted);
  margin-left: 3px;
}

.cc-readonly {
  font-size: 12px;
  color: var(--ink-muted);
}

/* Subsidy Grant Card */
.subsidy-grant-card {
  margin: 18px 24px;
  padding: 16px 20px;
  border-radius: 12px;
  background: #f8fbff;
  border: 1px solid #bfdbfe;
}

.sg-title {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #1e40af;
  font-size: 14px;
  margin-bottom: 12px;
}

.sg-form {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}

.sg-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.sg-field.is-grow {
  flex: 1;
  min-width: 200px;
}

.biz-tag {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: #334155;
}

.dir-pill {
  display: inline-block;
  font-size: 12.5px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 6px;
}

.dir-pill.is-in {
  background: #ecfdf5;
  color: #059669;
}

.dir-pill.is-freeze {
  background: #fffbeb;
  color: #b45309;
}

.dir-pill.is-out {
  background: #fef2f2;
  color: #dc2626;
}

@media (max-width: 1120px) {
  .tb-kpi-grid,
  .catalog-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
