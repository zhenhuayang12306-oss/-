<template>
  <div class="orders-page">
    <div v-if="auth.isVolunteer" class="role-tabs">
      <div class="segmented-control full-seg" role="tablist">
        <button type="button" :class="{ active: viewAs === 'VOLUNTEER' }" @click="switchView('VOLUNTEER')">我接的履约单</button>
        <button type="button" :class="{ active: viewAs === 'REQUESTER' }" @click="switchView('REQUESTER')">我的助老需求</button>
      </div>
    </div>
    <h1 v-else class="section-title">我的助老服务进度</h1>

    <div v-if="!orders.length" class="empty-box">暂无相关服务工单记录</div>

    <div v-else class="order-list">
      <article v-for="o in orders" :key="o.id" class="order-item">
        <div class="order-head">
          <div>
            <h2 class="order-title">{{ o.categoryName }}服务</h2>
            <p class="order-sub">{{ o.elderName }} · {{ o.serviceBuildingName }} {{ o.serviceRoomNo }}</p>
          </div>
          <span class="status-inline" :class="statusClass(o.status)">{{ orderStatusLabel(o.status) }}</span>
        </div>

        <div class="order-body">
          <p class="meta">联系电话：{{ o.elderPhone }}</p>
          <p v-if="o.volunteerName" class="meta">服务志愿者：{{ o.volunteerName }}</p>
          <p v-if="o.status !== 'CANCELLED' && o.status !== 'REJECTED'" class="meta num-tabular">
            {{ o.status === 'COMPLETED' ? '实际结算：' + (o.settledCoins ?? o.estimatedCoins) + ' 币' : '预计折算：' + o.estimatedCoins + ' 币（优先公益补贴）' }}
          </p>
          <p class="meta-foot num-tabular">单号 {{ o.orderNo }}</p>
        </div>

        <div v-if="extractPhotos(o).length" class="photo-row">
          <img v-for="(u, idx) in extractPhotos(o)" :key="idx" :src="u" alt="完工现场水印照片" class="thumb" />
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
        <div style="margin-bottom: 10px">评分：<van-rate v-model="evalForm.elderRating" color="#0c5a46" /></div>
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
import { onMounted, reactive, ref } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { orderStatusLabel } from '@/utils/formatters'

const auth = useAuthStore()
const viewAs = ref(auth.isVolunteer && !auth.isElder && !auth.isFamily ? 'VOLUNTEER' : 'REQUESTER')
const orders = ref<any[]>([])

const activeOrder = ref<any>(null)
const checkInShow = ref(false)
const checkOutShow = ref(false)
const evalShow = ref(false)
const uploadedUrl = ref('')

const geoForm = reactive({ mockLocation: true, mode: 'NEAR', remark: '' })
const evalForm = reactive({ elderRating: 5, elderComment: '非常满意，准时耐心。', complaint: false, complaintReason: '' })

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
      lat, lng: baseLng, mockLocation: geoForm.mockLocation, remark: geoForm.remark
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
      lat, lng, mockLocation: true, photoUrls: [uploadedUrl.value], remark: geoForm.remark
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
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
}

.empty-box {
  text-align: center;
  padding: 56px 16px;
  color: var(--ink-muted);
  font-size: var(--text-body);
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.order-item {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 16px;
}

.order-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.order-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--ink-primary);
}

.order-sub {
  margin: 3px 0 0;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.order-body {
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

.photo-row {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.thumb {
  width: 110px;
  height: 74px;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--line);
}

.actions {
  margin-top: 14px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
