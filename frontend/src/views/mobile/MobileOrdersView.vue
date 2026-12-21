<template>
  <div ref="pageRef" class="orders-page">
    <div v-if="auth.isVolunteer" class="role-tabs">
      <div class="segmented-control full-seg" role="tablist">
        <button type="button" :class="{ active: viewAs === 'VOLUNTEER' }" @click="switchView('VOLUNTEER')">我接的履约单</button>
        <button type="button" :class="{ active: viewAs === 'REQUESTER' }" @click="switchView('REQUESTER')">我的助老需求</button>
      </div>
    </div>
    <h1 v-else class="section-title">我的助老服务进度</h1>

    <div v-if="!orders.length" class="empty-box">
      <PhClipboardText :size="34" weight="duotone" class="empty-ic" />
      <strong>暂无相关服务工单记录</strong>
      <span>预约或认领任务后，将在这里实时追踪每一步履约进展</span>
    </div>

    <div v-else class="order-list">
      <article v-for="o in orders" :key="o.id" class="order-item">
        <div class="order-head">
          <div>
            <h2 class="order-title">{{ o.categoryName }}服务</h2>
            <p class="order-sub">{{ o.elderName }} · {{ o.serviceBuildingName }} {{ o.serviceRoomNo }}</p>
          </div>
          <span class="status-inline" :class="statusClass(o.status)">{{ orderStatusLabel(o.status) }}</span>
        </div>

        <!-- 4-Step Visual Progress Stepper -->
        <div v-if="o.status !== 'CANCELLED'" class="progress-stepper">
          <div
            v-for="(step, idx) in buildSteps(o.status)"
            :key="step.label"
            class="step-node"
            :class="[step.state]"
          >
            <span class="step-dot"></span>
            <span class="step-lbl">{{ step.label }}</span>
            <span v-if="idx < 3" class="step-line"></span>
          </div>
        </div>

        <div class="order-body">
          <p class="meta"><PhPhoneCall :size="14" weight="duotone" />联系电话：{{ o.elderPhone }}</p>
          <p v-if="o.volunteerName" class="meta"><PhUser :size="14" weight="duotone" />服务志愿者：{{ o.volunteerName }}</p>
          <p v-if="o.status !== 'CANCELLED' && o.status !== 'REJECTED'" class="meta num-tabular">
            <PhCoins :size="14" weight="duotone" />
            {{
              o.status === 'COMPLETED'
                ? '实际结算：' + (o.settledCoins ?? o.estimatedCoins) + ' 币'
                : '预计折算：' + o.estimatedCoins + ' 币（优先公益补贴）'
            }}
          </p>
          <p class="meta-foot num-tabular">单号 {{ o.orderNo }}</p>
        </div>

        <!-- Clickable Watermark Photos with Fullscreen Preview -->
        <div v-if="extractPhotos(o).length" class="photo-row">
          <button
            v-for="(u, idx) in extractPhotos(o)"
            :key="idx"
            type="button"
            class="photo-thumb-btn"
            @click="previewPhotos(extractPhotos(o), idx)"
          >
            <img :src="u" alt="完工现场水印照片" class="thumb" />
            <span class="photo-tip">点击放大</span>
          </button>
        </div>

        <div v-if="hasActions(o)" class="actions">
          <van-button
            v-if="o.status === 'PENDING' && viewAs === 'REQUESTER' && o.creatorUserId === auth.user?.id"
            size="small"
            type="danger"
            plain
            @click="cancelOrder(o.id)"
          >
            取消预约
          </van-button>
          <van-button v-if="o.status === 'ACCEPTED' && viewAs === 'VOLUNTEER'" size="small" type="primary" @click="openCheckIn(o)">
            上门签入打卡
          </van-button>
          <van-button v-if="o.status === 'IN_SERVICE' && viewAs === 'VOLUNTEER'" size="small" type="primary" @click="openCheckOut(o)">
            上传现场照并签出
          </van-button>
          <van-button v-if="o.status === 'WAIT_EVALUATE' && viewAs === 'REQUESTER'" size="small" type="primary" @click="openEvaluate(o)">
            服务评价与反馈
          </van-button>
        </div>
      </article>
    </div>

    <van-dialog v-model:show="checkInShow" title="上门签入位置核验" show-cancel-button @confirm="submitCheckIn">
      <div style="padding: 12px 16px">
        <van-cell title="演示模拟定位模式">
          <template #right-icon><van-switch v-model="geoForm.mockLocation" size="20" /></template>
        </van-cell>
        <van-radio-group v-model="geoForm.mode" direction="horizontal" style="padding: 8px 12px">
          <van-radio name="NEAR">楼栋围栏内</van-radio>
          <van-radio name="FAR">模拟偏离 500 米</van-radio>
        </van-radio-group>
        <van-field v-model="geoForm.remark" label="签入备注" placeholder="已到达老人家门口" />
      </div>
    </van-dialog>

    <van-dialog v-model:show="checkOutShow" title="完工签出并加盖现场水印" show-cancel-button @confirm="submitCheckOut">
      <div style="padding: 12px 16px">
        <input type="file" accept="image/*" @change="onFileSelected" />
        <div v-if="uploadedUrl" style="margin-top: 8px">
          <img :src="uploadedUrl" alt="已上传水印照" style="width: 100%; border-radius: 8px" />
        </div>
        <van-field v-model="geoForm.remark" label="完工说明" placeholder="已协助完成助老服务" />
      </div>
    </van-dialog>

    <van-dialog v-model:show="evalShow" title="服务质量评价" show-cancel-button @confirm="submitEvaluate">
      <div style="padding: 12px 16px">
        <div style="margin-bottom: 10px">评分：<van-rate v-model="evalForm.elderRating" color="#d97706" /></div>
        <van-field v-model="evalForm.elderComment" label="服务评价" placeholder="志愿者服务态度与质量如何" />
        <van-cell title="遇到问题需人工核查">
          <template #right-icon><van-switch v-model="evalForm.complaint" size="20" /></template>
        </van-cell>
        <van-field v-if="evalForm.complaint" v-model="evalForm.complaintReason" label="问题说明" placeholder="请填写具体情况" />
      </div>
    </van-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { showImagePreview, showSuccessToast, showFailToast } from 'vant'
import { PhClipboardText, PhCoins, PhPhoneCall, PhUser } from '@phosphor-icons/vue'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { orderStatusLabel } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const { staggerReveal } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const viewAs = ref(auth.isVolunteer && !auth.isElder && !auth.isFamily ? 'VOLUNTEER' : 'REQUESTER')
const orders = ref<any[]>([])

const activeOrder = ref<any>(null)
const checkInShow = ref(false)
const checkOutShow = ref(false)
const evalShow = ref(false)
const uploadedUrl = ref('')

const geoForm = reactive({ mockLocation: true, mode: 'NEAR', remark: '' })
const evalForm = reactive({ elderRating: 5, elderComment: '非常满意，准时耐心。', complaint: false, complaintReason: '' })

function buildSteps(status: string) {
  const isRisk = status === 'REVIEW_REQUIRED' || status === 'REJECTED'
  const lastLabel = isRisk ? '风控复核' : '已完结'
  let activeIdx = 0
  if (status === 'ACCEPTED') activeIdx = 1
  else if (status === 'IN_SERVICE' || status === 'WAIT_EVALUATE') activeIdx = 2
  else if (status === 'COMPLETED' || isRisk) activeIdx = 3

  const labels = ['已下单', '已接单', '服务中', lastLabel]
  return labels.map((label, idx) => {
    let state = 'is-wait'
    if (idx < activeIdx) state = 'is-done'
    else if (idx === activeIdx) state = isRisk ? 'is-risk' : 'is-active'
    return { label, state }
  })
}

function previewPhotos(urls: string[], startPosition: number) {
  showImagePreview({ images: urls, startPosition })
}

function switchView(mode: string) {
  viewAs.value = mode
  loadOrders()
}

function statusClass(s: string) {
  if (s === 'COMPLETED') return 'ok'
  if (s === 'REVIEW_REQUIRED' || s === 'REJECTED') return 'danger'
  if (s === 'PENDING') return 'warn'
  if (s === 'CANCELLED') return ''
  return 'accent'
}

function hasActions(o: any) {
  if (o.status === 'PENDING' && viewAs.value === 'REQUESTER' && o.creatorUserId === auth.user?.id) return true
  if (o.status === 'ACCEPTED' && viewAs.value === 'VOLUNTEER') return true
  if (o.status === 'IN_SERVICE' && viewAs.value === 'VOLUNTEER') return true
  if (o.status === 'WAIT_EVALUATE' && viewAs.value === 'REQUESTER') return true
  return false
}

function extractPhotos(o: any): string[] {
  const res: string[] = []
  for (const l of o.fulfillmentLogs || []) {
    if (l.photoUrls) {
      try {
        const arr = JSON.parse(l.photoUrls)
        if (Array.isArray(arr)) res.push(...arr)
      } catch {}
    }
  }
  return res
}

async function loadOrders() {
  const res: any = await orderApi.listMy({ viewAs: viewAs.value, pageNum: 1, pageSize: 20 })
  orders.value = res.data?.records || []
  await nextTick()
  staggerReveal(pageRef.value, '.order-item', { y: 12, duration: 0.42, stagger: 0.05 })
}

async function cancelOrder(id: number) {
  try {
    await orderApi.cancel(id)
    showSuccessToast('已取消预约并退还额度')
    loadOrders()
  } catch {}
}

function openCheckIn(o: any) {
  activeOrder.value = o
  geoForm.mode = 'NEAR'
  geoForm.remark = '已按约到达目标楼栋'
  checkInShow.value = true
}

async function submitCheckIn() {
  try {
    const baseLat = Number(activeOrder.value.serviceLat)
    const baseLng = Number(activeOrder.value.serviceLng)
    const lat = geoForm.mode === 'NEAR' ? baseLat + 0.0002 : baseLat + 0.0048
    const res: any = await orderApi.checkIn(activeOrder.value.id, {
      lat,
      lng: baseLng,
      mockLocation: geoForm.mockLocation,
      remark: geoForm.remark
    })
    showSuccessToast(res.message || '签入成功')
    loadOrders()
  } catch {}
}

function openCheckOut(o: any) {
  activeOrder.value = o
  uploadedUrl.value = ''
  geoForm.remark = '已完成上门服务'
  checkOutShow.value = true
}

async function onFileSelected(ev: Event) {
  const input = ev.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file || !activeOrder.value) return
  try {
    const gridLabel = `${activeOrder.value.serviceGridName || ''} ${activeOrder.value.serviceBuildingName || ''}`
    const res: any = await orderApi.uploadWatermark(file, gridLabel, activeOrder.value.orderNo)
    uploadedUrl.value = res.data.url
    showSuccessToast('水印照片上传成功')
  } catch {}
}

async function submitCheckOut() {
  if (!uploadedUrl.value) {
    showFailToast('请先上传至少一张现场照片')
    return
  }
  try {
    const lat = Number(activeOrder.value.serviceLat) + 0.0001
    const lng = Number(activeOrder.value.serviceLng)
    await orderApi.checkOut(activeOrder.value.id, {
      lat,
      lng,
      mockLocation: true,
      photoUrls: [uploadedUrl.value],
      remark: geoForm.remark
    })
    showSuccessToast('完工签出成功')
    loadOrders()
  } catch {}
}

function openEvaluate(o: any) {
  activeOrder.value = o
  evalForm.elderRating = 5
  evalForm.elderComment = '服务很周到，非常满意。'
  evalForm.complaint = false
  evalForm.complaintReason = ''
  evalShow.value = true
}

async function submitEvaluate() {
  try {
    const res: any = await orderApi.evaluate(activeOrder.value.id, evalForm)
    showSuccessToast(res.message || '评价完成')
    loadOrders()
  } catch {}
}

onMounted(loadOrders)
</script>

<style scoped>
.orders-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.full-seg {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(2, 1fr);
}

.section-title {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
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
  color: #1e40af;
}

.empty-box strong {
  color: var(--ink-primary);
  font-size: 15px;
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.order-item {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 15px;
  padding: 15px 16px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
}

.order-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  padding-bottom: 11px;
  border-bottom: 1px solid var(--line);
}

.order-title {
  margin: 0;
  font-size: 16.5px;
  font-weight: 700;
  color: var(--ink-primary);
}

.order-sub {
  margin: 3px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

/* 4-Step Progress Stepper */
.progress-stepper {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 13px 2px 11px;
  border-bottom: 1px dashed var(--line);
}

.step-node {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
}

.step-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #cbd5e1;
  position: relative;
  z-index: 2;
}

.step-node.is-done .step-dot {
  background: #059669;
}

.step-node.is-active .step-dot {
  background: #1e40af;
  box-shadow: 0 0 0 4px rgba(30, 64, 175, 0.18);
}

.step-node.is-risk .step-dot {
  background: #dc2626;
  box-shadow: 0 0 0 4px rgba(220, 38, 38, 0.18);
}

.step-lbl {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--ink-muted);
}

.step-node.is-done .step-lbl {
  color: #047857;
}
.step-node.is-active .step-lbl {
  color: #1e40af;
  font-weight: 700;
}
.step-node.is-risk .step-lbl {
  color: #dc2626;
  font-weight: 700;
}

.step-line {
  position: absolute;
  top: 4px;
  left: 55%;
  width: 90%;
  height: 2px;
  background: #e2e8f0;
  z-index: 1;
}

.step-node.is-done .step-line {
  background: #059669;
}

.order-body {
  padding-top: 10px;
}

.meta {
  margin: 5px 0;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: var(--text-body);
  color: var(--ink-secondary);
}

.meta-foot {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.photo-row {
  display: flex;
  gap: 8px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.photo-thumb-btn {
  position: relative;
  appearance: none;
  border: none;
  padding: 0;
  background: transparent;
  border-radius: 9px;
  overflow: hidden;
  cursor: pointer;
}

.thumb {
  width: 124px;
  height: 82px;
  object-fit: cover;
  display: block;
  border-radius: 9px;
  border: 1px solid var(--line);
}

.photo-tip {
  position: absolute;
  bottom: 4px;
  right: 4px;
  padding: 1px 6px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.72);
  color: #ffffff;
  font-size: 10.5px;
}

.actions {
  margin-top: 14px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
