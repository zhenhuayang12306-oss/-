<template>
  <div ref="pageRef" class="review-page">
    <!-- Top Header & Filter -->
    <section class="workspace-sheet review-header-card" data-tour="reviews-head">
      <div class="workspace-head" style="border-bottom: none">
        <div>
          <div class="title-row">
            <h1 class="workspace-title">{{ auth.isAdmin ? '异常工单终审裁决台' : '本网格异常工单现场核实台' }}</h1>
            <span class="pending-badge num-tabular">当前列表 {{ records.length }} 条</span>
          </div>
          <p class="workspace-desc">
            {{
              auth.isAdmin
                ? '地理围栏偏离、服务时长异常或低星评价工单已自动拦截并暂缓结算，结合现场水印照与网格员核实说明做出终审裁定'
                : '请对归属本网格的异常工单进行上门/电话核实并上报核查说明，提交后由居委会管理员统筹裁定与资金结算'
            }}
          </p>
        </div>
        <div class="workspace-toolbar">
          <div class="segmented-control" role="tablist" aria-label="复核筛选">
            <button type="button" :class="{ active: decisionFilter === 'PENDING' }" @click="setFilter('PENDING')">
              待人工复核
            </button>
            <button type="button" :class="{ active: decisionFilter === '' }" @click="setFilter('')">
              全部记录
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- Evidence Review Card Stream -->
    <div v-loading="loading" class="evidence-stream" data-tour="reviews-stream">
      <div v-if="!loading && !records.length" class="empty-sheet">
        <PhCheckCircle :size="36" weight="duotone" class="empty-ic" />
        <strong>当前筛选条件下暂无异常拦截工单</strong>
        <span>所有已核验工单均已按账务规范完成结算或归档。</span>
      </div>

      <article
        v-for="row in records"
        :key="row.id"
        class="evidence-card"
        :class="{ 'is-pending': row.status === 'REVIEW_REQUIRED' }"
      >
        <!-- Left Column: Watermark Site Photo + Geofence Distance Meter -->
        <div class="ev-left">
          <div class="photo-stage">
            <el-image
              v-if="firstPhoto(row)"
              :src="firstPhoto(row)"
              :preview-src-list="[firstPhoto(row)]"
              preview-teleported
              fit="cover"
              class="ev-photo"
            />
            <div v-else class="photo-empty">
              <PhCamera :size="26" weight="duotone" />
              <span>暂未上传现场水印照</span>
            </div>
            <span v-if="firstPhoto(row)" class="photo-badge">
              <PhCamera :size="12" weight="fill" />点击放大验真
            </span>
          </div>

          <div class="geo-meter-box num-tabular">
            <div class="geo-top">
              <span class="geo-lbl"><PhMapPin :size="14" weight="duotone" />电子围栏实测</span>
              <strong :class="isGeoOver(row) ? 'is-over' : 'is-safe'">
                {{ formatDistance(row) }}
              </strong>
            </div>
            <div class="geo-track">
              <div
                class="geo-fill gsap-meter"
                :class="isGeoOver(row) ? 'is-over' : 'is-safe'"
                :data-ratio="geoRatio(row)"
              ></div>
              <span class="geo-threshold" title="标准围栏阈值 200 米"></span>
            </div>
            <div class="geo-scale">
              <span>0m</span>
              <span class="thresh-lbl">阈值 200m</span>
              <span>500m+</span>
            </div>
          </div>
        </div>

        <!-- Right Column: Risk Tags, Duration Compare, Field Note, Decision CTA -->
        <div class="ev-right">
          <div class="ev-head">
            <div>
              <div class="ev-order-line num-tabular">
                <strong>{{ row.orderNo }}</strong>
                <span class="ev-cat">{{ row.categoryName }}</span>
                <span class="ev-coin">{{ row.estimatedCoins }} 币</span>
              </div>
              <div class="ev-people">
                受益老人：<b>{{ row.elderName }}</b> · 承接志愿者：<b>{{ row.volunteerName || '-' }}</b>
              </div>
            </div>
            <span class="status-inline" :class="row.anomalyReview?.decision === 'PENDING' || row.status === 'REVIEW_REQUIRED' ? 'warn' : 'ok'">
              {{ reviewDecisionLabel(row.anomalyReview?.decision || row.status) }}
            </span>
          </div>

          <!-- Risk Trigger Pills -->
          <div class="risk-row">
            <span class="risk-label"><PhWarningCircle :size="15" weight="fill" />拦截触发原因</span>
            <div class="risk-tags">
              <span v-for="(tag, idx) in parseRiskTags(row.riskReasons)" :key="idx" class="risk-pill">
                {{ tag }}
              </span>
            </div>
          </div>

          <!-- Duration Comparison -->
          <div class="metric-strip num-tabular">
            <div class="m-chip">
              <span>实测服务时长</span>
              <strong>{{ row.actualMinutes ?? '-' }} 分钟</strong>
            </div>
            <div class="m-chip">
              <span>类目预估时长</span>
              <strong>{{ row.estimatedHours }} 小时</strong>
            </div>
            <div class="m-chip">
              <span>服务楼栋</span>
              <strong>{{ row.serviceGridName }} {{ row.serviceBuildingName }}</strong>
            </div>
          </div>

          <!-- Grid Worker Field Verification Note -->
          <div v-if="row.anomalyReview?.reviewComment" class="field-note-box">
            <div class="fn-head">
              <PhNotePencil :size="15" weight="duotone" />
              <span>网格员现场核实 / 复核说明</span>
            </div>
            <p class="fn-text">{{ row.anomalyReview.reviewComment }}</p>
          </div>
          <div v-else class="field-note-empty">
            暂无网格员一线核实说明，建议先由责任网格员上门或电话核查后裁定。
          </div>

          <!-- Action Footer -->
          <div class="ev-footer">
            <span class="ev-hint">
              {{ auth.isAdmin ? '终审裁定将直接触发时间币结算或驳回防刷单' : '网格员仅上报核实证据，资金裁定权归居委会管理员' }}
            </span>
            <div class="ev-actions">
              <el-button v-if="row.status === 'REVIEW_REQUIRED' && auth.isAdmin" type="primary" @click="openDecide(row)">
                <PhGavel :size="15" style="margin-right: 5px" />终审裁定
              </el-button>
              <el-button
                v-else-if="row.status === 'REVIEW_REQUIRED' && auth.isGridWorker"
                type="primary"
                plain
                @click="openFieldNote(row)"
              >
                <PhNotePencil :size="15" style="margin-right: 5px" />
                {{ row.anomalyReview?.reviewComment ? '更新核实说明' : '现场核实上报' }}
              </el-button>
              <span v-else class="done-chip"><PhCheckCircle :size="15" weight="fill" />已办结</span>
            </div>
          </div>
        </div>
      </article>
    </div>

    <!-- 居委会管理员裁定弹窗 -->
    <el-dialog v-model="decideVisible" title="居委会管理员异常工单终审裁定" width="600px" top="6vh">
      <div style="max-height: 74vh; overflow-y: auto; padding-right: 4px">
        <div v-if="currentRow" style="margin-bottom: 16px">
          <el-descriptions :column="2" border size="small" label-width="110px">
            <el-descriptions-item label="工单编号">{{ currentRow.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="触发风控">
              <span class="risk-inline-txt">{{ parseRiskTags(currentRow.riskReasons).join(' · ') }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="预估时间币">{{ currentRow.estimatedCoins }} 币</el-descriptions-item>
            <el-descriptions-item label="实际时长">{{ currentRow.actualMinutes }} 分钟</el-descriptions-item>
            <el-descriptions-item label="围栏校验距离" :span="2">
              {{ latestDistance(currentRow) }} 米（标准阈值不超过 200 米）
            </el-descriptions-item>
            <el-descriptions-item v-if="currentRow.anomalyReview?.reviewComment" label="网格员核实意见" :span="2">
              <span style="color: #1e40af; font-weight: 600">{{ currentRow.anomalyReview.reviewComment }}</span>
            </el-descriptions-item>
          </el-descriptions>
          <div v-if="firstPhoto(currentRow)" style="margin-top: 12px; text-align: center">
            <img :src="firstPhoto(currentRow)" style="max-width: 100%; max-height: 210px; border-radius: 8px; border: 1px solid var(--line)" />
          </div>
        </div>

        <el-form :model="decideForm" label-width="105px">
          <el-form-item label="裁定结论" required>
            <el-radio-group v-model="decideForm.decision" style="display: flex; flex-wrap: nowrap; gap: 12px">
              <el-radio value="APPROVED_ORIGINAL">原样通过结算</el-radio>
              <el-radio value="APPROVED_ADJUSTED">调时长结算</el-radio>
              <el-radio value="REJECTED">驳回判刷单</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="decideForm.decision === 'APPROVED_ADJUSTED'" label="核定时长(分)">
            <el-input-number v-model="decideForm.adjustedMinutes" :min="5" :max="300" />
          </el-form-item>
          <el-form-item v-if="decideForm.decision === 'APPROVED_ADJUSTED'" label="核定结算币">
            <el-input-number v-model="decideForm.adjustedCoins" :min="1" :precision="2" />
          </el-form-item>
          <el-form-item label="复核意见" required>
            <el-input v-model="decideForm.reviewComment" type="textarea" placeholder="请输入核查结论与处理依据" />
          </el-form-item>
        </el-form>
      </div>

      <template #footer>
        <el-button @click="decideVisible = false">取消</el-button>
        <el-button type="primary" @click="submitDecide">确认裁定</el-button>
      </template>
    </el-dialog>

    <!-- 网格员一线核实上报弹窗 -->
    <el-dialog v-model="fieldNoteVisible" title="网格员一线现场核实上报" width="520px">
      <div v-if="currentRow" style="margin-bottom: 12px; font-size: 13.5px; color: var(--ink-secondary)">
        工单 <strong>{{ currentRow.orderNo }}</strong>（{{ currentRow.categoryName }}） · 老人 {{ currentRow.elderName }}
      </div>
      <el-input
        v-model="fieldNoteText"
        type="textarea"
        :rows="4"
        placeholder="请输入上门或电话核实情况（至少 4 个字），提交后供居委会管理员作为终审依据"
      />
      <template #footer>
        <el-button @click="fieldNoteVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFieldNote">上报居委会</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  PhCamera,
  PhCheckCircle,
  PhGavel,
  PhMapPin,
  PhNotePencil,
  PhWarningCircle
} from '@phosphor-icons/vue'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { parseRiskTags, reviewDecisionLabel } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const { staggerReveal, animateBars } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const loading = ref(false)
const records = ref<any[]>([])
const decisionFilter = ref('PENDING')

const decideVisible = ref(false)
const fieldNoteVisible = ref(false)
const fieldNoteText = ref('')
const currentRow = ref<any>(null)
const decideForm = reactive({
  decision: 'APPROVED_ORIGINAL',
  adjustedMinutes: 30,
  adjustedCoins: 10,
  reviewComment: ''
})

function setFilter(v: string) {
  decisionFilter.value = v
  loadData()
}

function firstPhoto(row: any): string {
  const logs = row.fulfillmentLogs || []
  for (const l of logs) {
    if (l.photoUrls) {
      try {
        const arr = JSON.parse(l.photoUrls)
        if (Array.isArray(arr) && arr.length > 0) return arr[0]
      } catch {}
    }
  }
  return ''
}

function latestDistance(row: any): number | string {
  const logs = row.fulfillmentLogs || []
  return logs.length ? logs[logs.length - 1].distanceMeters : '-'
}

function formatDistance(row: any): string {
  const d = latestDistance(row)
  return d === '-' ? '无定位记录' : `${d} 米`
}

function isGeoOver(row: any): boolean {
  const d = Number(latestDistance(row))
  return !isNaN(d) && d > 200
}

function geoRatio(row: any): number {
  const d = Number(latestDistance(row))
  if (isNaN(d)) return 0.04
  return Math.max(0.05, Math.min(1, d / 500))
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await orderApi.listReviews({ decision: decisionFilter.value || undefined, pageNum: 1, pageSize: 30 })
    records.value = res.data?.records || []
    await nextTick()
    staggerReveal(pageRef.value, '.evidence-card', { y: 14, duration: 0.45, stagger: 0.055 })
    animateBars(pageRef.value, '.gsap-meter')
  } finally {
    loading.value = false
  }
}

function openDecide(row: any) {
  currentRow.value = row
  decideForm.decision = 'APPROVED_ORIGINAL'
  decideForm.adjustedMinutes = row.actualMinutes || 30
  decideForm.adjustedCoins = Number(row.estimatedCoins || 10)
  decideForm.reviewComment = '经核查现场水印照片及双方说明，予以裁定处理'
  decideVisible.value = true
}

async function submitDecide() {
  await orderApi.decideReview(currentRow.value.id, decideForm)
  ElMessage.success('复核裁定已生效并完成账务联动')
  decideVisible.value = false
  loadData()
}

function openFieldNote(row: any) {
  currentRow.value = row
  fieldNoteText.value = ''
  fieldNoteVisible.value = true
}

async function submitFieldNote() {
  if (fieldNoteText.value.trim().length < 4) {
    ElMessage.warning('现场核实说明不少于 4 个字')
    return
  }
  await orderApi.submitFieldNote(currentRow.value.id, fieldNoteText.value.trim())
  ElMessage.success('现场核实说明已上报居委会管理员')
  fieldNoteVisible.value = false
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.review-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.review-header-card {
  overflow: visible;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pending-badge {
  font-size: 12px;
  font-weight: 700;
  padding: 2px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
}

.evidence-stream {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 180px;
}

.empty-sheet {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 56px 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
  color: var(--ink-muted);
}

.empty-ic {
  color: #059669;
}

.empty-sheet strong {
  color: var(--ink-primary);
  font-size: 15px;
}

.evidence-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px 20px;
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr);
  gap: 20px;
  box-shadow: 0 2px 12px rgba(15, 23, 42, 0.03);
  cursor: default;
}

.evidence-card.is-pending {
  border-left: 4px solid #dc2626;
}

/* Left evidence panel */
.ev-left {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.photo-stage {
  position: relative;
  width: 100%;
  height: 142px;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid var(--line);
  background: #f8fafc;
}

.ev-photo {
  width: 100%;
  height: 100%;
  display: block;
  cursor: zoom-in;
}

.photo-empty {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--ink-muted);
  font-size: 12.5px;
}

.photo-badge {
  position: absolute;
  bottom: 8px;
  right: 8px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.72);
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  pointer-events: none;
}

.geo-meter-box {
  background: #f8fafc;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 10px 12px;
}

.geo-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  margin-bottom: 8px;
}

.geo-lbl {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--ink-secondary);
  font-weight: 600;
}

.geo-top strong.is-safe {
  color: #059669;
}

.geo-top strong.is-over {
  color: #dc2626;
}

.geo-track {
  position: relative;
  height: 8px;
  border-radius: 999px;
  background: #e2e8f0;
  overflow: visible;
}

.geo-fill {
  height: 100%;
  width: 100%;
  border-radius: 999px;
  transform-origin: left center;
}

.geo-fill.is-safe {
  background: #059669;
}

.geo-fill.is-over {
  background: #dc2626;
}

.geo-threshold {
  position: absolute;
  left: 40%;
  top: -3px;
  bottom: -3px;
  width: 2px;
  background: #b91c1c;
  border-radius: 2px;
}

.geo-scale {
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 11px;
  color: var(--ink-muted);
}

.thresh-lbl {
  color: #b91c1c;
  font-weight: 600;
}

/* Right decision panel */
.ev-right {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.ev-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.ev-order-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 15px;
  color: var(--ink-primary);
}

.ev-cat {
  font-size: 12.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
  background: #eff6ff;
  color: #1e40af;
}

.ev-coin {
  font-size: 12.5px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 6px;
  background: #fffbeb;
  color: #b45309;
}

.ev-people {
  margin-top: 4px;
  font-size: 13px;
  color: var(--ink-muted);
}

.ev-people b {
  color: var(--ink-primary);
  font-weight: 600;
}

.risk-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.risk-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12.5px;
  font-weight: 700;
  color: #dc2626;
}

.risk-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.risk-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: #fef2f2;
  color: #b91c1c;
  border: 1px solid #fecaca;
}

.metric-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.m-chip {
  background: #f8fafc;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px 11px;
}

.m-chip span {
  display: block;
  font-size: 11.5px;
  color: var(--ink-muted);
}

.m-chip strong {
  display: block;
  margin-top: 2px;
  font-size: 13.5px;
  color: var(--ink-primary);
}

.field-note-box {
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  border-radius: 10px;
  padding: 10px 14px;
}

.fn-head {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 700;
  color: #1e40af;
}

.fn-text {
  margin: 4px 0 0;
  font-size: 13.5px;
  color: #1e3a8a;
  line-height: 1.5;
}

.field-note-empty {
  font-size: 12.5px;
  color: var(--ink-muted);
  background: #f8fafc;
  border: 1px dashed var(--line-strong);
  border-radius: 8px;
  padding: 8px 12px;
}

.ev-footer {
  margin-top: auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding-top: 8px;
}

.ev-hint {
  font-size: 12px;
  color: var(--ink-muted);
}

.done-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 600;
  color: #059669;
}

.risk-inline-txt {
  color: #dc2626;
  font-weight: 600;
}

@media (max-width: 900px) {
  .evidence-card {
    grid-template-columns: 1fr;
  }
  .metric-strip {
    grid-template-columns: 1fr;
  }
}
</style>
