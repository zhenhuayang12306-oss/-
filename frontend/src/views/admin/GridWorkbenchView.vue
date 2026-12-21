<template>
  <div ref="pageRef" class="gw-page" v-loading="loading">
    <!-- 顶部包片责任身份条 -->
    <section class="gw-banner gw-anim" data-tour="grid-banner">
      <div class="gw-banner-left">
        <div class="gw-kicker">
          <span class="gw-code num-tabular">{{ grid.gridCode || 'GRID' }}</span>
          <span class="gw-role-pill">网格员一线包片工作台</span>
          <span class="gw-live-tag">
            <span class="pulse-dot" aria-hidden="true"><i class="pulse-ring"></i><i class="pulse-core"></i></span>
            本网数据已隔离锁定
          </span>
        </div>
        <h1>{{ grid.gridName || '我的责任网格' }}</h1>
        <p>
          您仅管理归属本网格内的老人档案、代客下单、异常现场核实与驿站线下核销；资金补贴与异常终审由居委会管理员统筹把关。
        </p>
      </div>

      <div class="gw-quick-actions" data-tour="grid-actions">
        <button type="button" class="gw-btn gw-btn--primary" @click="$router.push('/admin/elders')">
          <PhUserPlus :size="16" weight="bold" aria-hidden="true" />
          <span>上门代建档案</span>
        </button>
        <button type="button" class="gw-btn" @click="$router.push('/admin/orders?status=PENDING')">
          <PhClipboardText :size="16" weight="bold" aria-hidden="true" />
          <span>代下单与协调</span>
        </button>
        <button type="button" class="gw-btn" @click="$router.push('/admin/timebank')">
          <PhQrCode :size="16" weight="bold" aria-hidden="true" />
          <span>驿站扫码核销</span>
        </button>
      </div>
    </section>

    <!-- 4 项本网格动态滚数 Bento KPI（均可点击直达对应业务台） -->
    <section class="gw-kpi-row num-tabular">
      <button type="button" class="gw-kpi-card gw-anim" @click="$router.push('/admin/elders')">
        <div class="kpi-head">
          <span class="kpi-ico is-blue"><PhUsersThree :size="18" weight="duotone" /></span>
          <span class="kpi-lbl">本网格在册老人</span>
          <PhArrowUpRight :size="15" weight="bold" class="kpi-arrow" aria-hidden="true" />
        </div>
        <strong class="kpi-num">{{ kpiNum.elderCount }}<small>人</small></strong>
        <span class="kpi-sub">重点独居失能 {{ grid.focusElderCount ?? 0 }} 人 · 无手机 {{ grid.noPhoneCount ?? 0 }} 人</span>
      </button>

      <button type="button" class="gw-kpi-card is-warn gw-anim" @click="$router.push('/admin/orders?status=PENDING')">
        <div class="kpi-head">
          <span class="kpi-ico is-warn"><PhClock :size="18" weight="duotone" /></span>
          <span class="kpi-lbl">本网格待接工单</span>
          <PhArrowUpRight :size="15" weight="bold" class="kpi-arrow" aria-hidden="true" />
        </div>
        <strong class="kpi-num">{{ kpiNum.pendingOrderCount }}<small>单</small></strong>
        <span class="kpi-sub">点击进入本网格工单就近协调派单</span>
      </button>

      <button type="button" class="gw-kpi-card is-danger gw-anim" @click="$router.push('/admin/reviews')">
        <div class="kpi-head">
          <span class="kpi-ico is-danger"><PhShieldWarning :size="18" weight="duotone" /></span>
          <span class="kpi-lbl">待我现场核实异常</span>
          <PhArrowUpRight :size="15" weight="bold" class="kpi-arrow" aria-hidden="true" />
        </div>
        <strong class="kpi-num">{{ kpiNum.reviewOrderCount }}<small>单</small></strong>
        <span class="kpi-sub">上门核实实情后上报居委会终审</span>
      </button>

      <button type="button" class="gw-kpi-card is-ok gw-anim" @click="$router.push('/admin/timebank')">
        <div class="kpi-head">
          <span class="kpi-ico is-ok"><PhGift :size="18" weight="duotone" /></span>
          <span class="kpi-lbl">驿站待核销物资</span>
          <PhArrowUpRight :size="15" weight="bold" class="kpi-arrow" aria-hidden="true" />
        </div>
        <strong class="kpi-num">{{ kpiNum.pendingExchangeCount }}<small>笔</small></strong>
        <span class="kpi-sub">居民凭 8 位核销码到驿站领取</span>
      </button>
    </section>

    <!-- 本网格下属 3 栋楼实况卡片（点击楼栋直达该楼栋在册老人档案） -->
    <section class="gw-buildings-section gw-anim">
      <div class="gw-sec-head">
        <div class="sec-title-row">
          <PhBuildings :size="18" weight="duotone" class="sec-ico" />
          <h2>责任楼栋巡访概览</h2>
        </div>
        <span class="gw-sec-meta num-tabular">共 {{ (grid.buildings || []).length }} 栋楼归属本网格 · 点击楼栋查看本栋老人</span>
      </div>
      <div class="gw-bld-grid num-tabular">
        <button
          v-for="b in (grid.buildings || [])"
          :key="b.buildingId"
          type="button"
          class="gw-bld-card"
          :class="{ 'has-alert': (b.alertCount || 0) > 0 }"
          @click="goBuildingElders(b.buildingName)"
        >
          <div class="bld-top">
            <div class="bld-name-row">
              <span v-if="(b.alertCount || 0) > 0" class="pulse-dot is-danger" aria-hidden="true">
                <i class="pulse-ring"></i><i class="pulse-core"></i>
              </span>
              <PhBuildings v-else :size="16" weight="duotone" class="bld-ok-ico" />
              <strong>{{ b.buildingName }}</strong>
            </div>
            <span class="bld-badge" :class="(b.alertCount || 0) > 0 ? 'is-danger' : 'is-ok'">
              {{ (b.alertCount || 0) > 0 ? `${b.alertCount} 条待办` : '运行平稳' }}
            </span>
          </div>
          <div class="bld-nums">
            <span>在册老人 <b>{{ b.elderCount }}</b> 人</span>
            <span>无手机档案 <b>{{ b.noPhoneCount }}</b> 人</span>
          </div>
          <div class="bld-cta">
            <span>查看本栋老人档案</span>
            <PhArrowUpRight :size="13" weight="bold" aria-hidden="true" />
          </div>
        </button>
      </div>
    </section>

    <!-- 双列实操区 -->
    <section class="gw-two-col">
      <article class="gw-panel gw-anim" data-tour="grid-verify">
        <div class="gw-sec-head">
          <div>
            <h2>需现场核实的异常工单</h2>
            <p class="gw-sec-desc">核实打卡漂移或差评实情并填写说明，提交后由居委会管理员终审裁定</p>
          </div>
          <button type="button" class="gw-text-link" @click="$router.push('/admin/reviews')">全部记录</button>
        </div>

        <div v-if="!reviewOrders.length" class="gw-empty">本网格当前无待核实异常工单。</div>
        <ul v-else class="gw-list">
          <li v-for="r in reviewOrders" :key="r.orderId" class="gw-item">
            <div class="gw-item-main">
              <div class="gw-item-title">
                <span class="tag-danger">待核实</span>
                <strong>{{ r.categoryName }}</strong>
                <span class="gw-loc">{{ r.buildingName }} {{ r.roomNo }} · {{ r.elderName }}</span>
              </div>
              <p class="gw-item-sub">风控触发：{{ parseRiskTags(r.riskReasons).join('、') }}</p>
              <p v-if="r.reviewComment" class="gw-note-box">{{ r.reviewComment }}</p>
            </div>
            <button type="button" class="gw-mini-btn" @click="openNoteDialog(r)">
              {{ r.reviewComment ? '补充说明' : '现场核实' }}
            </button>
          </li>
        </ul>

        <div class="gw-sub-block">
          <div class="gw-sec-head">
            <h3>本网格重点巡访长辈（本网联系方式已放行）</h3>
            <button type="button" class="gw-text-link" @click="$router.push('/admin/elders')">查看全部</button>
          </div>
          <div class="gw-elder-grid num-tabular">
            <div v-for="e in focusElders" :key="e.elderId" class="gw-elder-row">
              <div>
                <strong>{{ e.name }}</strong>
                <span v-if="e.noPhoneAccount" class="e-tag">无手机</span>
                <span v-if="e.disabilityLevel >= 1" class="e-tag is-focus">失能{{ e.disabilityLevel }}级</span>
                <span v-else-if="e.isSolitary === 1" class="e-tag is-focus">独居</span>
              </div>
              <span class="e-addr">{{ e.buildingName }} {{ e.roomNo }} · {{ e.phone }}</span>
            </div>
          </div>
        </div>
      </article>

      <article class="gw-panel gw-anim" data-tour="grid-orders">
        <div class="gw-sec-head">
          <div>
            <h2>本网格公海待接工单</h2>
            <p class="gw-sec-desc">超过预期未认领的急单，可点击就近协调本网格志愿者上门</p>
          </div>
          <button type="button" class="gw-text-link" @click="$router.push('/admin/orders?status=PENDING')">去调度台</button>
        </div>

        <div v-if="!pendingOrders.length" class="gw-empty">本网格公海工单已全部认领，暂无积压。</div>
        <ul v-else class="gw-list">
          <li v-for="p in pendingOrders" :key="p.orderId" class="gw-item">
            <div class="gw-item-main">
              <div class="gw-item-title">
                <span :class="p.urgencyLevel === 'URGENT' ? 'tag-warn' : 'tag-blue'">
                  {{ p.urgencyLevel === 'URGENT' ? '加急' : '常规' }}
                </span>
                <strong>{{ p.categoryName }}</strong>
                <span class="gw-loc">{{ p.buildingName }} {{ p.roomNo }} · {{ p.elderName }}</span>
              </div>
              <p class="gw-item-sub num-tabular">联系电话：{{ p.phone || '无手机（网格代办）' }} · 提报于 {{ p.createdAt }}</p>
            </div>
            <button type="button" class="gw-mini-btn" @click="$router.push('/admin/orders?status=PENDING')">
              协调派单
            </button>
          </li>
        </ul>
      </article>
    </section>

    <!-- 网格员提交现场核实说明弹窗 -->
    <el-dialog v-model="noteVisible" title="提交一线现场核实说明（上报居委会终审）" width="520px">
      <div v-if="activeReview" class="note-meta">
        <p><strong>工单：</strong>{{ activeReview.orderNo }}（{{ activeReview.categoryName }}）</p>
        <p><strong>老人与楼栋：</strong>{{ activeReview.elderName }} · {{ activeReview.buildingName }} {{ activeReview.roomNo }}</p>
        <p><strong>触发风控：</strong><span style="color: #dc2626">{{ parseRiskTags(activeReview.riskReasons).join('、') }}</span></p>
      </div>
      <el-input
        v-model="fieldNoteText"
        type="textarea"
        :rows="4"
        placeholder="请如实填写上门或电话核实情况（如：已上门向老人确认，志愿者按时完成助餐服务，定位偏差系楼宇遮挡所致，建议正常结算）"
      />
      <p class="note-tip">说明：网格员仅负责一线核实上报，最终资金放行或驳回由居委会管理员统一裁定。</p>
      <template #footer>
        <el-button @click="noteVisible = false">取消</el-button>
        <el-button type="primary" :loading="submittingNote" @click="submitFieldNote">提交上报</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  PhArrowUpRight,
  PhBuildings,
  PhClipboardText,
  PhClock,
  PhGift,
  PhQrCode,
  PhShieldWarning,
  PhUserPlus,
  PhUsersThree
} from '@phosphor-icons/vue'
import { gridApi, orderApi } from '@/api'
import { parseRiskTags } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const router = useRouter()
const { staggerReveal, tweenNumbers } = useMotionPreference()

function goBuildingElders(buildingName: string) {
  router.push({ path: '/admin/elders', query: { buildingName } })
}
const pageRef = ref<HTMLElement | null>(null)
const loading = ref(false)
const grid = ref<any>({})
const pendingOrders = ref<any[]>([])
const reviewOrders = ref<any[]>([])
const focusElders = ref<any[]>([])

const kpiNum = reactive({
  elderCount: 0,
  pendingOrderCount: 0,
  reviewOrderCount: 0,
  pendingExchangeCount: 0
})

const noteVisible = ref(false)
const submittingNote = ref(false)
const activeReview = ref<any>(null)
const fieldNoteText = ref('')

async function loadWorkbench(playIntro = false) {
  loading.value = true
  try {
    const res: any = await gridApi.workbench()
    const data = res.data || {}
    grid.value = data.grid || {}
    pendingOrders.value = data.pendingOrders || []
    reviewOrders.value = data.reviewOrders || []
    focusElders.value = data.focusElders || []

    await nextTick()
    tweenNumbers(kpiNum, {
      elderCount: Number(grid.value.elderCount ?? 0),
      pendingOrderCount: Number(grid.value.pendingOrderCount ?? 0),
      reviewOrderCount: Number(grid.value.reviewOrderCount ?? 0),
      pendingExchangeCount: Number(grid.value.pendingExchangeCount ?? 0)
    })
    if (playIntro) {
      staggerReveal(pageRef.value, '.gw-anim')
    }
  } finally {
    loading.value = false
  }
}

function openNoteDialog(row: any) {
  activeReview.value = row
  fieldNoteText.value = ''
  noteVisible.value = true
}

async function submitFieldNote() {
  if (fieldNoteText.value.trim().length < 4) {
    ElMessage.warning('请至少填写 4 个字的现场核实说明')
    return
  }
  submittingNote.value = true
  try {
    await orderApi.submitFieldNote(activeReview.value.orderId, fieldNoteText.value.trim())
    ElMessage.success('现场核实说明已上报居委会管理员')
    noteVisible.value = false
    await loadWorkbench(false)
  } finally {
    submittingNote.value = false
  }
}

onMounted(() => loadWorkbench(true))
</script>

<style scoped>
.gw-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.gw-banner {
  background: linear-gradient(135deg, #16337d 0%, #1e40af 58%, #2563eb 100%);
  color: #ffffff;
  border-radius: 16px;
  padding: 22px 26px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  box-shadow: 0 8px 24px rgba(30, 64, 175, 0.16);
}

.gw-kicker {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.gw-code {
  font-family: "IBM Plex Mono", ui-monospace, monospace;
  font-size: 12px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.22);
}

.gw-role-pill {
  font-size: 12.5px;
  color: #dbeafe;
  font-weight: 600;
}

.gw-live-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(22, 163, 74, 0.25);
  color: #dcfce7;
}

.pulse-dot {
  position: relative;
  width: 9px;
  height: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.pulse-core {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #4ade80;
  position: relative;
  z-index: 2;
}

.pulse-ring {
  position: absolute;
  inset: -2px;
  border-radius: 50%;
  background: #4ade80;
  opacity: 0.45;
  animation: gw-pulse 2s ease-out infinite;
}

.pulse-dot.is-danger .pulse-core,
.pulse-dot.is-danger .pulse-ring {
  background: #dc2626;
}

@keyframes gw-pulse {
  0% { transform: scale(0.7); opacity: 0.65; }
  75% { transform: scale(2.1); opacity: 0; }
  100% { transform: scale(2.1); opacity: 0; }
}

.gw-banner h1 { margin: 0; font-size: 23px; font-weight: 800; }
.gw-banner p { margin: 6px 0 0; font-size: 13.5px; color: #e0e7ff; max-width: 660px; }

.gw-quick-actions { display: flex; gap: 10px; flex-wrap: wrap; }

.gw-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 15px;
  border-radius: 10px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.14);
  color: #ffffff;
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 150ms ease, transform 150ms ease;
}

.gw-btn:hover { background: rgba(255, 255, 255, 0.24); transform: translateY(-2px); }
.gw-btn--primary { background: #ffffff; color: #1e40af; border-color: #ffffff; }
.gw-btn--primary:hover { background: #eff6ff; }

.gw-kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.gw-kpi-card {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  background: #ffffff;
  border: 1px solid #dbe4f0;
  border-radius: 14px;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
  transition: border-color 160ms ease, transform 200ms var(--ease-out), box-shadow 200ms var(--ease-out);
}

.gw-kpi-card:hover {
  border-color: #1e40af;
  transform: translateY(-3px);
  box-shadow: 0 12px 24px rgba(30, 64, 175, 0.1);
}

.gw-kpi-card:hover .kpi-arrow {
  color: #1e40af;
  transform: translate(2px, -2px);
}

.kpi-head { display: flex; align-items: center; gap: 8px; width: 100%; }
.kpi-arrow {
  margin-left: auto;
  color: #94a3b8;
  transition: color 150ms ease, transform 150ms ease;
}
.kpi-ico {
  width: 30px; height: 30px; border-radius: 8px;
  display: inline-flex; align-items: center; justify-content: center;
}
.kpi-ico.is-blue { background: #eff6ff; color: #1e40af; }
.kpi-ico.is-warn { background: #fef3c7; color: #d97706; }
.kpi-ico.is-danger { background: #fee2e2; color: #dc2626; }
.kpi-ico.is-ok { background: #dcfce7; color: #16a34a; }

.kpi-lbl { font-size: 13px; color: #475569; font-weight: 600; }
.kpi-num { font-family: "IBM Plex Sans", sans-serif; font-size: 30px; font-weight: 800; color: #0f172a; line-height: 1.05; }
.kpi-num small { font-size: 13px; font-weight: 600; color: #64748b; margin-left: 4px; }
.kpi-sub { font-size: 12.5px; color: #64748b; }

.gw-buildings-section,
.gw-panel {
  background: #ffffff;
  border: 1px solid #dbe4f0;
  border-radius: 14px;
  padding: 18px 20px;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
}

.gw-sec-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 12px;
}

.sec-title-row { display: inline-flex; align-items: center; gap: 8px; }
.sec-ico { color: #1e40af; }

.gw-sec-head h2,
.gw-sec-head h3 { margin: 0; font-size: 15.5px; font-weight: 700; color: #0f172a; }
.gw-sec-desc,
.gw-sec-meta { margin: 3px 0 0; font-size: 12.5px; color: #64748b; }

.gw-bld-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.gw-bld-card {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 14px 16px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: transform 180ms ease, border-color 160ms ease, box-shadow 180ms ease, background-color 160ms ease;
}

.gw-bld-card:hover {
  transform: translateY(-2px);
  border-color: #1e40af;
  background: #ffffff;
  box-shadow: 0 8px 18px rgba(30, 64, 175, 0.09);
}

.gw-bld-card:hover .bld-cta {
  color: #1e40af;
}

.gw-bld-card.has-alert { border-color: #fca5a5; background: #fef2f2; }

.bld-top { display: flex; justify-content: space-between; align-items: center; }
.bld-name-row { display: inline-flex; align-items: center; gap: 7px; }
.bld-ok-ico { color: #16a34a; }
.bld-top strong { font-size: 15px; color: #0f172a; }

.bld-badge { font-size: 12px; font-weight: 700; padding: 2px 10px; border-radius: 999px; }
.bld-badge.is-ok { background: #dcfce7; color: #166534; }
.bld-badge.is-danger { background: #fee2e2; color: #991b1b; }

.bld-nums { display: flex; justify-content: space-between; font-size: 13px; color: #475569; }
.bld-nums b { color: #0f172a; }

.bld-cta {
  padding-top: 8px;
  border-top: 1px dashed #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  transition: color 150ms ease;
}

.gw-two-col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.gw-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 10px; }

.gw-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.gw-item-main { min-width: 0; flex: 1; }
.gw-item-title { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; font-size: 14px; }
.gw-loc { font-size: 13px; color: #475569; }
.gw-item-sub { margin: 4px 0 0; font-size: 12.5px; color: #64748b; }

.gw-note-box {
  margin: 6px 0 0;
  padding: 6px 10px;
  border-radius: 6px;
  background: #eff6ff;
  color: #1e40af;
  font-size: 12.5px;
}

.tag-danger, .tag-warn, .tag-blue {
  font-size: 11.5px; font-weight: 700; padding: 2px 8px; border-radius: 999px;
}
.tag-danger { background: #fee2e2; color: #b91c1c; }
.tag-warn { background: #fef3c7; color: #b45309; }
.tag-blue { background: #dbeafe; color: #1d4ed8; }

.gw-mini-btn {
  appearance: none; height: 32px; padding: 0 12px; border-radius: 8px;
  border: 1px solid #1e40af; background: #ffffff; color: #1e40af;
  font-size: 12.5px; font-weight: 600; white-space: nowrap; cursor: pointer;
  transition: background-color 150ms ease, color 150ms ease;
}
.gw-mini-btn:hover { background: #1e40af; color: #ffffff; }

.gw-text-link {
  appearance: none; border: none; background: transparent; color: #1e40af;
  font-size: 13px; font-weight: 600; white-space: nowrap; flex-shrink: 0; cursor: pointer;
}

.gw-empty {
  padding: 24px; text-align: center; color: #64748b; font-size: 13.5px;
  background: #f8fafc; border-radius: 10px;
}

.gw-sub-block { margin-top: 18px; padding-top: 16px; border-top: 1px solid #e2e8f0; }
.gw-elder-grid { display: flex; flex-direction: column; gap: 8px; }
.gw-elder-row {
  display: flex; justify-content: space-between; align-items: center; gap: 10px;
  padding: 9px 12px; border-radius: 8px; background: #f8fafc; font-size: 13px;
}
.e-tag { margin-left: 6px; font-size: 11px; padding: 1px 6px; border-radius: 4px; background: #e2e8f0; color: #334155; }
.e-tag.is-focus { background: #fef3c7; color: #92400e; }
.e-addr { color: #475569; font-size: 12.5px; }

.note-meta { background: #f8fafc; border-radius: 8px; padding: 10px 14px; margin-bottom: 12px; font-size: 13.5px; }
.note-meta p { margin: 4px 0; }
.note-tip { margin: 8px 0 0; font-size: 12.5px; color: #64748b; }

@media (max-width: 1100px) {
  .gw-kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .gw-bld-grid, .gw-two-col { grid-template-columns: 1fr; }
}
</style>
