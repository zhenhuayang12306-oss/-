<template>
  <div ref="pageRef" class="dispatch-page">
    <!-- Interactive Status Bento Filter Strip -->
    <div class="status-bento-grid num-tabular" data-tour="orders-kpi">
      <button
        v-for="card in statusCards"
        :key="card.status"
        type="button"
        class="status-bento-card reveal-card"
        :class="[card.tone, { active: query.status === card.status }]"
        @click="onStatusCardClick(card.status, $event)"
      >
        <div class="sb-top">
          <span class="sb-label">{{ card.label }}</span>
          <span class="sb-icon"><component :is="card.icon" :size="20" weight="duotone" /></span>
        </div>
        <div class="sb-val">{{ animCounts[card.key] }}<small>单</small></div>
        <div class="sb-sub">{{ card.sub }}</div>
      </button>
    </div>

    <!-- Main Dispatch Sheet -->
    <section class="workspace-sheet reveal-card">
      <div class="workspace-head" data-tour="orders-head">
        <div>
          <h1 class="workspace-title">助老工单调度台</h1>
          <p class="workspace-desc">
            支持无手机老人 PC 端代客下单、状态秒筛与离线 Haversine 四维加权可解释智能推荐派单
          </p>
        </div>
        <div class="workspace-toolbar" data-tour="orders-toolbar">
          <el-input
            v-model="query.keyword"
            placeholder="搜索工单号"
            clearable
            style="width: 185px"
            @keyup.enter="handleSearch"
          />
          <el-button @click="handleSearch">
            <PhMagnifyingGlass :size="15" style="margin-right: 5px" />查询
          </el-button>
          <el-button type="primary" @click="openProxyDialog">
            <PhPlusCircle :size="16" style="margin-right: 5px" />代无手机老人下单
          </el-button>
        </div>
      </div>

      <el-table :data="records" v-loading="loading" class="modern-table" style="width: 100%">
        <el-table-column label="工单与服务类目" min-width="215">
          <template #default="{ row }">
            <div class="order-no-line">
              <span class="primary-cell num-tabular order-no-txt">{{ row.orderNo }}</span>
              <span v-if="row.urgencyLevel === 'URGENT'" class="urgent-chip">加急</span>
            </div>
            <div class="secondary-cell">{{ row.categoryName }} · {{ orderChannelLabel(row.orderChannel) }}</div>
          </template>
        </el-table-column>

        <el-table-column label="受益老人与服务楼栋" min-width="195">
          <template #default="{ row }">
            <div class="primary-cell text-ellipsis">{{ row.elderName }}</div>
            <div class="secondary-cell text-ellipsis" :title="`${row.serviceGridName} ${row.serviceBuildingName} ${row.serviceRoomNo}`">
              {{ row.serviceGridName }} {{ row.serviceBuildingName }} {{ row.serviceRoomNo }}
            </div>
          </template>
        </el-table-column>

        <el-table-column label="承接志愿者" width="120" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="row.volunteerName ? 'primary-cell' : 'pending-vol'">
              {{ row.volunteerName || '公海待接 / 待派' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="预估折算" width="94">
          <template #default="{ row }">
            <span class="coin-tag num-tabular">{{ row.estimatedCoins }} 币</span>
          </template>
        </el-table-column>

        <el-table-column label="当前状态" width="110">
          <template #default="{ row }">
            <span class="status-inline" :class="statusClass(row.status)">{{ orderStatusLabel(row.status) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="调度操作" width="145">
          <template #default="{ row }">
            <div class="action-links">
              <el-button v-if="row.status === 'PENDING'" link type="primary" @click="openRecommend(row)">
                <PhSparkle :size="15" weight="duotone" style="margin-right: 3px" />智能推荐
              </el-button>
              <el-button v-if="row.status === 'PENDING'" link type="danger" @click="cancelOrder(row)">撤单</el-button>
              <span v-else class="secondary-cell">已进入后续环节</span>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="sheet-footer">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </section>

    <!-- 代无手机老人下单弹窗（GRID_PROXY） -->
    <el-dialog v-model="proxyVisible" title="网格 / 居委代无手机老人下单" width="520px">
      <el-form label-width="100px">
        <el-form-item label="受益老人" required>
          <el-select v-model="proxyForm.elderId" filterable placeholder="选择在册老人档案" style="width: 100%">
            <el-option
              v-for="e in proxyElders"
              :key="e.id"
              :label="`${e.name}（${e.gridName} ${e.buildingName} · 补贴 ${e.monthlySubsidyBalance ?? 0} 币）`"
              :value="e.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="服务类目" required>
          <el-select v-model="proxyForm.categoryId" placeholder="选择助老服务项目" style="width: 100%">
            <el-option
              v-for="c in categories"
              :key="c.id"
              :label="`${c.categoryName}（${c.baseHours}h · 约 ${(c.baseHours * c.difficultyFactor * 10).toFixed(0)} 币）`"
              :value="c.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="紧急程度">
          <el-radio-group v-model="proxyForm.urgencyLevel">
            <el-radio value="NORMAL">常规上门</el-radio>
            <el-radio value="URGENT">紧急加急（优先推送）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="代办说明">
          <el-input
            v-model="proxyForm.remark"
            type="textarea"
            :rows="3"
            placeholder="例如：老人独居无手机，请于明天上午 9 点上门协助买菜与代取降压药"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="proxyVisible = false">取消</el-button>
        <el-button type="primary" :loading="proxySubmitting" @click="submitProxyOrder">
          确认代客下单（优先扣公益补贴）
        </el-button>
      </template>
    </el-dialog>

    <!-- 可解释多属性加权智能推荐派单弹窗（零 ECharts，原生可解释候选评分卡 + GSAP 四维得分条） -->
    <el-dialog v-model="recVisible" title="离线 Haversine 多属性加权智能推荐派单" width="920px" top="5vh">
      <div ref="recBodyRef" class="rec-dialog-body">
        <div v-if="recData" class="rec-summary-card num-tabular">
          <div class="rec-sum-left">
            <span class="rec-badge"><PhSparkle :size="15" weight="duotone" />可解释调度引擎</span>
            <strong>{{ recData.orderNo }}</strong>
            <span class="rec-cat">{{ recData.categoryName }}</span>
          </div>
          <div class="rec-weights">
            <span class="w-pill is-dist">距离 {{ recData.weights.distance }}</span>
            <span class="w-pill is-skill">技能 {{ recData.weights.skill }}</span>
            <span class="w-pill is-rate">评分 {{ recData.weights.rating }}</span>
            <span class="w-pill is-load">负载 {{ recData.weights.load }}</span>
          </div>
        </div>

        <div v-if="!recData?.candidates?.length" class="empty-rec">暂无可指派的空闲认证志愿者</div>

        <div v-else class="cand-list">
          <article
            v-for="(cand, idx) in recData.candidates"
            :key="cand.volunteerUserId"
            class="cand-card"
            :class="{ 'is-top': idx === 0 }"
          >
            <div class="cand-head">
              <div class="cand-ident">
                <span class="rank-badge num-tabular" :class="{ 'is-first': idx === 0 }">#{{ idx + 1 }}</span>
                <div>
                  <div class="cand-name-row">
                    <strong>{{ cand.realName }}</strong>
                    <span v-if="idx === 0" class="top-pick-tag">算法首选推荐</span>
                  </div>
                  <div class="cand-meta">
                    <span class="meta-chip"><PhMapPin :size="13" weight="duotone" />球面距离 {{ cand.distanceKm }} km</span>
                    <span class="meta-chip">{{ cand.homeGridName }}</span>
                  </div>
                </div>
              </div>

              <div class="cand-score-cta">
                <div class="total-score num-tabular">
                  <span class="ts-label">综合推荐分</span>
                  <strong class="ts-val">{{ cand.totalScore }}</strong>
                </div>
                <el-button type="primary" @click="confirmDispatch(cand)">一键指派</el-button>
              </div>
            </div>

            <!-- 4-Dimension Weighted Breakdown Bars (GSAP scaleX animated) -->
            <div class="dim-grid num-tabular">
              <div class="dim-item">
                <div class="dim-label-row">
                  <span>距离加权</span>
                  <strong>{{ cand.scoreBreakdown.distanceWeighted }}</strong>
                </div>
                <div class="dim-track">
                  <div
                    class="dim-fill is-dist gsap-meter"
                    :data-ratio="dimRatio(cand.scoreBreakdown.distanceWeighted, recData.weights.distance)"
                  ></div>
                </div>
              </div>

              <div class="dim-item">
                <div class="dim-label-row">
                  <span>技能匹配</span>
                  <strong>{{ cand.scoreBreakdown.skillWeighted }}</strong>
                </div>
                <div class="dim-track">
                  <div
                    class="dim-fill is-skill gsap-meter"
                    :data-ratio="dimRatio(cand.scoreBreakdown.skillWeighted, recData.weights.skill)"
                  ></div>
                </div>
              </div>

              <div class="dim-item">
                <div class="dim-label-row">
                  <span>历史评分</span>
                  <strong>{{ cand.scoreBreakdown.ratingWeighted }}</strong>
                </div>
                <div class="dim-track">
                  <div
                    class="dim-fill is-rate gsap-meter"
                    :data-ratio="dimRatio(cand.scoreBreakdown.ratingWeighted, recData.weights.rating)"
                  ></div>
                </div>
              </div>

              <div class="dim-item">
                <div class="dim-label-row">
                  <span>空闲负载</span>
                  <strong>{{ cand.scoreBreakdown.loadWeighted }}</strong>
                </div>
                <div class="dim-track">
                  <div
                    class="dim-fill is-load gsap-meter"
                    :data-ratio="dimRatio(cand.scoreBreakdown.loadWeighted, recData.weights.load)"
                  ></div>
                </div>
              </div>
            </div>
          </article>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  PhCheckCircle,
  PhClipboardText,
  PhClockCountdown,
  PhMagnifyingGlass,
  PhMapPin,
  PhPlusCircle,
  PhSparkle,
  PhWarningCircle
} from '@phosphor-icons/vue'
import { elderApi, orderApi, systemApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { orderChannelLabel, orderStatusLabel } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const route = useRoute()
const { staggerReveal, tweenNumbers, animateBars, springTap } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const recBodyRef = ref<HTMLElement | null>(null)

const loading = ref(false)
const records = ref<any[]>([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 12, status: String(route.query.status || ''), keyword: '' })

const animCounts = reactive({ all: 0, pending: 0, review: 0, completed: 0 })

const statusCards = [
  { key: 'all' as const, status: '', label: '全部工单', sub: '点击查看全量台账 →', tone: 'is-blue', icon: PhClipboardText },
  { key: 'pending' as const, status: 'PENDING', label: '公海待接 / 待派', sub: '点击筛选待派单 →', tone: 'is-amber', icon: PhClockCountdown },
  { key: 'review' as const, status: 'REVIEW_REQUIRED', label: '风控异常待核', sub: '点击筛选待复核单 →', tone: 'is-red', icon: PhWarningCircle },
  { key: 'completed' as const, status: 'COMPLETED', label: '已完结归档', sub: '点击筛选已完结单 →', tone: 'is-emerald', icon: PhCheckCircle }
]

const recVisible = ref(false)
const recData = ref<any>(null)

const proxyVisible = ref(false)
const proxySubmitting = ref(false)
const proxyElders = ref<any[]>([])
const categories = ref<any[]>([])
const proxyForm = reactive({
  elderId: undefined as number | undefined,
  categoryId: undefined as number | undefined,
  urgencyLevel: 'NORMAL',
  remark: ''
})

function statusClass(s: string) {
  if (s === 'COMPLETED') return 'ok'
  if (s === 'REVIEW_REQUIRED' || s === 'REJECTED') return 'danger'
  if (s === 'PENDING') return 'warn'
  if (s === 'CANCELLED') return ''
  return 'accent'
}

function dimRatio(weightedVal: number, weight: number): number {
  const maxForDim = Math.max(1, Number(weight || 0.25) * 100)
  return Math.max(0.06, Math.min(1, Number(weightedVal || 0) / maxForDim))
}

function onStatusCardClick(st: string, ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
  query.status = st
  query.pageNum = 1
  loadData()
}

function handleSearch() {
  query.pageNum = 1
  loadData()
}

async function loadStatusCounts() {
  try {
    const [allR, penR, revR, comR]: any = await Promise.all([
      orderApi.listAdmin({ pageNum: 1, pageSize: 1 }),
      orderApi.listAdmin({ pageNum: 1, pageSize: 1, status: 'PENDING' }),
      orderApi.listAdmin({ pageNum: 1, pageSize: 1, status: 'REVIEW_REQUIRED' }),
      orderApi.listAdmin({ pageNum: 1, pageSize: 1, status: 'COMPLETED' })
    ])
    tweenNumbers(animCounts, {
      all: allR.data?.total || 0,
      pending: penR.data?.total || 0,
      review: revR.data?.total || 0,
      completed: comR.data?.total || 0
    })
  } catch {}
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await orderApi.listAdmin(query)
    records.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function openProxyDialog() {
  const scopedGridId = auth.isGridWorker && !auth.isAdmin ? auth.user?.gridId : undefined
  const [eRes, cRes]: any = await Promise.all([
    elderApi.list({ pageNum: 1, pageSize: 60, gridId: scopedGridId }),
    categories.value.length ? Promise.resolve({ data: categories.value }) : systemApi.listCategories()
  ])
  proxyElders.value = eRes.data?.records || []
  categories.value = cRes.data || []
  proxyForm.elderId = proxyElders.value[0]?.id
  proxyForm.categoryId = categories.value[0]?.id
  proxyForm.urgencyLevel = 'NORMAL'
  proxyForm.remark = ''
  proxyVisible.value = true
}

async function submitProxyOrder() {
  if (!proxyForm.elderId || !proxyForm.categoryId) {
    ElMessage.warning('请选择受益老人和服务类目')
    return
  }
  proxySubmitting.value = true
  try {
    await orderApi.create({
      elderId: proxyForm.elderId,
      categoryId: proxyForm.categoryId,
      orderChannel: 'GRID_PROXY',
      urgencyLevel: proxyForm.urgencyLevel,
      remark: proxyForm.remark.trim() || '社区网格员/管理员代无手机老人登记预约'
    })
    ElMessage.success('代客下单成功，已优先预扣公益补贴并进入调度公海')
    proxyVisible.value = false
    await Promise.all([loadData(), loadStatusCounts()])
  } finally {
    proxySubmitting.value = false
  }
}

async function openRecommend(row: any) {
  const res: any = await orderApi.recommendVolunteers(row.id)
  recData.value = res.data
  recVisible.value = true
  await nextTick()
  staggerReveal(recBodyRef.value, '.cand-card', { y: 12, duration: 0.42, stagger: 0.05 })
  animateBars(recBodyRef.value, '.gsap-meter')
}

async function confirmDispatch(candidate: any) {
  await orderApi.dispatch(recData.value.orderId, {
    volunteerUserId: candidate.volunteerUserId,
    scoreSnapshot: candidate
  })
  ElMessage.success(`已指派给志愿者 ${candidate.realName}`)
  recVisible.value = false
  await Promise.all([loadData(), loadStatusCounts()])
}

async function cancelOrder(row: any) {
  await ElMessageBox.confirm(`确认取消工单 ${row.orderNo} 并原路解冻额度？`, '确认取消')
  await orderApi.cancel(row.id)
  ElMessage.success('工单已取消，补贴与时间币已原路解冻')
  await Promise.all([loadData(), loadStatusCounts()])
}

onMounted(async () => {
  await Promise.all([loadData(), loadStatusCounts()])
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-card')
})
</script>

<style scoped>
.dispatch-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.status-bento-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.status-bento-card {
  appearance: none;
  font-family: inherit;
  text-align: left;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px 18px;
  cursor: pointer;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
  transition: transform 180ms var(--ease-out), border-color 180ms var(--ease-out), box-shadow 180ms var(--ease-out), background-color 180ms var(--ease-out);
}

.status-bento-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.06);
}

.status-bento-card.active {
  border-color: #1e40af;
  background: linear-gradient(155deg, #ffffff 0%, #eff6ff 100%);
  box-shadow: 0 0 0 2px rgba(30, 64, 175, 0.14);
}

.sb-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sb-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-muted);
}

.sb-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.status-bento-card.is-blue .sb-icon {
  background: #eff6ff;
  color: #1e40af;
}
.status-bento-card.is-amber .sb-icon {
  background: #fffbeb;
  color: #d97706;
}
.status-bento-card.is-red .sb-icon {
  background: #fef2f2;
  color: #dc2626;
}
.status-bento-card.is-emerald .sb-icon {
  background: #ecfdf5;
  color: #059669;
}

.sb-val {
  margin-top: 10px;
  font-size: 28px;
  font-weight: 800;
  color: var(--ink-primary);
  letter-spacing: -0.03em;
  line-height: 1.1;
}

.sb-val small {
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-muted);
  margin-left: 4px;
}

.sb-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.order-no-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.order-no-txt {
  word-break: break-all;
}

.text-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.primary-cell {
  font-weight: 600;
  color: var(--ink-primary);
}

.secondary-cell {
  font-size: var(--text-sm);
  color: var(--ink-muted);
  margin-top: 2px;
}

.pending-vol {
  font-size: 12.5px;
  color: #b45309;
  font-weight: 600;
}

.urgent-chip {
  font-size: 11px;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 4px;
  background: #fee2e2;
  color: #dc2626;
  white-space: nowrap;
  flex-shrink: 0;
}

.coin-tag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 6px;
  background: #fffbeb;
  color: #b45309;
  font-weight: 700;
  font-size: 13px;
}

.action-links {
  display: flex;
  align-items: center;
  gap: 10px;
}

.action-links :deep(.el-button + .el-button) {
  margin-left: 0;
}

/* Recommend Modal */
.rec-dialog-body {
  max-height: 75vh;
  overflow-y: auto;
  padding-right: 4px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.rec-summary-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding: 12px 16px;
  background: #f8fafc;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.rec-sum-left {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}

.rec-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 9px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
  font-size: 12px;
  font-weight: 700;
}

.rec-cat {
  color: var(--ink-muted);
  font-size: 13px;
}

.rec-weights {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.w-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
}

.w-pill.is-dist {
  background: #eff6ff;
  color: #1e40af;
}
.w-pill.is-skill {
  background: #ecfdf5;
  color: #047857;
}
.w-pill.is-rate {
  background: #fffbeb;
  color: #b45309;
}
.w-pill.is-load {
  background: #eef2ff;
  color: #4338ca;
}

.empty-rec {
  text-align: center;
  padding: 36px 12px;
  color: var(--ink-muted);
}

.cand-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cand-card {
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px 16px;
  cursor: default;
}

.cand-card.is-top {
  border-color: #1e40af;
  background: linear-gradient(180deg, #f8fbff 0%, #ffffff 100%);
  box-shadow: 0 6px 18px rgba(30, 64, 175, 0.08);
}

.cand-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.cand-ident {
  display: flex;
  align-items: center;
  gap: 12px;
}

.rank-badge {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #f1f5f9;
  color: #475569;
  font-weight: 800;
  font-size: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.rank-badge.is-first {
  background: #1e40af;
  color: #ffffff;
}

.cand-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  color: var(--ink-primary);
}

.top-pick-tag {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 999px;
  background: #1e40af;
  color: #ffffff;
}

.cand-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 3px;
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.cand-score-cta {
  display: flex;
  align-items: center;
  gap: 16px;
}

.total-score {
  text-align: right;
}

.ts-label {
  display: block;
  font-size: 11.5px;
  color: var(--ink-muted);
}

.ts-val {
  font-size: 24px;
  font-weight: 800;
  color: #1e40af;
  line-height: 1.1;
}

.dim-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  padding-top: 12px;
}

.dim-label-row {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--ink-secondary);
  margin-bottom: 5px;
}

.dim-label-row strong {
  color: var(--ink-primary);
}

.dim-track {
  height: 7px;
  border-radius: 999px;
  background: #e2e8f0;
  overflow: hidden;
}

.dim-fill {
  height: 100%;
  width: 100%;
  border-radius: 999px;
  transform-origin: left center;
}

.dim-fill.is-dist {
  background: #1e40af;
}
.dim-fill.is-skill {
  background: #059669;
}
.dim-fill.is-rate {
  background: #d97706;
}
.dim-fill.is-load {
  background: #6366f1;
}

@media (max-width: 1120px) {
  .status-bento-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .dim-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
