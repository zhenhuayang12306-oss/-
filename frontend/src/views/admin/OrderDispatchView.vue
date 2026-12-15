<template>
  <section class="workspace-sheet">
    <div class="workspace-head">
      <div>
        <h1 class="workspace-title">助老工单调度台</h1>
        <p class="workspace-desc">支持按状态快速切换与离线 Haversine 四维加权智能推荐派单</p>
      </div>
      <div class="workspace-toolbar">
        <div class="segmented-control" role="tablist" aria-label="工单状态筛选">
          <button type="button" :class="{ active: query.status === '' }" @click="setStatusFilter('')">全部</button>
          <button type="button" :class="{ active: query.status === 'PENDING' }" @click="setStatusFilter('PENDING')">待接单</button>
          <button type="button" :class="{ active: query.status === 'REVIEW_REQUIRED' }" @click="setStatusFilter('REVIEW_REQUIRED')">待复核</button>
          <button type="button" :class="{ active: query.status === 'COMPLETED' }" @click="setStatusFilter('COMPLETED')">已完成</button>
        </div>
        <el-input v-model="query.keyword" placeholder="搜索工单号" clearable style="width: 175px" @keyup.enter="loadData" />
        <el-button type="primary" @click="loadData">查询</el-button>
      </div>
    </div>

    <el-table :data="records" v-loading="loading" class="modern-table" style="width: 100%">
      <el-table-column label="工单与服务类目" min-width="210">
        <template #default="{ row }">
          <div class="primary-cell num-tabular">{{ row.orderNo }}</div>
          <div class="secondary-cell">{{ row.categoryName }} · {{ orderChannelLabel(row.orderChannel) }}</div>
        </template>
      </el-table-column>

      <el-table-column label="受益老人与地址" min-width="195" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="primary-cell">{{ row.elderName }}</div>
          <div class="secondary-cell">{{ row.serviceGridName }} {{ row.serviceBuildingName }} {{ row.serviceRoomNo }}</div>
        </template>
      </el-table-column>

      <el-table-column label="服务志愿者" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.volunteerName || '待指派' }}</template>
      </el-table-column>

      <el-table-column label="预估折算" width="100">
        <template #default="{ row }">
          <span class="num-tabular">{{ row.estimatedCoins }} 币</span>
        </template>
      </el-table-column>

      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <span class="status-inline" :class="statusClass(row.status)">{{ orderStatusLabel(row.status) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button v-if="row.status === 'PENDING'" link type="primary" @click="openRecommend(row)">智能推荐</el-button>
          <el-button v-if="row.status === 'PENDING'" link type="danger" @click="cancelOrder(row)">撤单</el-button>
          <span v-else class="secondary-cell">无</span>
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

  <!-- 可解释多属性加权智能推荐派单弹窗 -->
  <el-dialog v-model="recVisible" title="多属性加权智能推荐派单" width="940px" top="5vh">
    <div style="max-height: 76vh; overflow-y: auto; padding-right: 4px">
      <div v-if="recData" class="rec-summary num-tabular">
        <span>目标工单：<strong>{{ recData.orderNo }}</strong>（{{ recData.categoryName }}）</span>
        <span>
          当前权重：距离 {{ recData.weights.distance }} / 技能 {{ recData.weights.skill }} / 评分 {{ recData.weights.rating }} / 负载 {{ recData.weights.load }}
        </span>
      </div>

      <div ref="scoreChartRef" style="width: 100%; height: 210px; margin: 12px 0;"></div>

      <el-table :data="recData?.candidates || []" class="modern-table" size="small" style="width: 100%">
        <el-table-column prop="realName" label="候选志愿者" width="115" show-overflow-tooltip />
        <el-table-column prop="homeGridName" label="常驻网格" min-width="165" show-overflow-tooltip />
        <el-table-column label="球面距离" width="90">
          <template #default="{ row }"><span class="num-tabular">{{ row.distanceKm }} km</span></template>
        </el-table-column>
        <el-table-column label="距离分" width="75">
          <template #default="{ row }"><span class="num-tabular">{{ row.scoreBreakdown.distanceWeighted }}</span></template>
        </el-table-column>
        <el-table-column label="技能分" width="75">
          <template #default="{ row }"><span class="num-tabular">{{ row.scoreBreakdown.skillWeighted }}</span></template>
        </el-table-column>
        <el-table-column label="评分分" width="75">
          <template #default="{ row }"><span class="num-tabular">{{ row.scoreBreakdown.ratingWeighted }}</span></template>
        </el-table-column>
        <el-table-column label="负载分" width="75">
          <template #default="{ row }"><span class="num-tabular">{{ row.scoreBreakdown.loadWeighted }}</span></template>
        </el-table-column>
        <el-table-column label="综合总分" width="85">
          <template #default="{ row }"><strong class="num-tabular" style="color: var(--accent)">{{ row.totalScore }}</strong></template>
        </el-table-column>
        <el-table-column label="指派" width="90">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="confirmDispatch(row)">指派</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '@/api'
import { orderChannelLabel, orderStatusLabel } from '@/utils/formatters'

const loading = ref(false)
const records = ref<any[]>([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 12, status: '', keyword: '' })

const recVisible = ref(false)
const recData = ref<any>(null)
const scoreChartRef = ref<HTMLElement>()

function statusClass(s: string) {
  if (s === 'COMPLETED') return 'ok'
  if (s === 'REVIEW_REQUIRED' || s === 'REJECTED') return 'danger'
  if (s === 'PENDING') return 'warn'
  if (s === 'CANCELLED') return ''
  return 'accent'
}

function setStatusFilter(st: string) {
  query.status = st
  query.pageNum = 1
  loadData()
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

async function openRecommend(row: any) {
  const res: any = await orderApi.recommendVolunteers(row.id)
  recData.value = res.data
  recVisible.value = true
  await nextTick()
  if (scoreChartRef.value) {
    const c = echarts.getInstanceByDom(scoreChartRef.value) || echarts.init(scoreChartRef.value)
    const top = (recData.value.candidates || []).slice(0, 6)
    c.setOption({
      color: ['#0C5A46', '#2563EB', '#64748B', '#B45309'],
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      legend: { top: 0, left: 0, itemWidth: 10, itemHeight: 10 },
      grid: { left: 10, right: 14, top: 34, bottom: 10, containLabel: true },
      xAxis: { type: 'category', data: top.map((v: any) => String(v.realName || '').replace(/\(.*?\)/g, '')) },
      yAxis: { type: 'value', max: 100, splitLine: { lineStyle: { color: '#ebeff4' } } },
      series: [
        { name: '距离加权', type: 'bar', stack: 's', barMaxWidth: 32, data: top.map((v: any) => v.scoreBreakdown.distanceWeighted) },
        { name: '技能加权', type: 'bar', stack: 's', data: top.map((v: any) => v.scoreBreakdown.skillWeighted) },
        { name: '评分加权', type: 'bar', stack: 's', data: top.map((v: any) => v.scoreBreakdown.ratingWeighted) },
        { name: '负载加权', type: 'bar', stack: 's', data: top.map((v: any) => v.scoreBreakdown.loadWeighted) }
      ]
    }, true)
    requestAnimationFrame(() => c.resize())
  }
}

async function confirmDispatch(candidate: any) {
  await orderApi.dispatch(recData.value.orderId, {
    volunteerUserId: candidate.volunteerUserId,
    scoreSnapshot: candidate
  })
  ElMessage.success(`已指派给志愿者 ${candidate.realName}`)
  recVisible.value = false
  loadData()
}

async function cancelOrder(row: any) {
  await ElMessageBox.confirm(`确认取消工单 ${row.orderNo} 并原路解冻额度？`, '确认取消')
  await orderApi.cancel(row.id)
  ElMessage.success('工单已取消，补贴与时间币已原路解冻')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.primary-cell {
  font-weight: 600;
  color: var(--ink-primary);
}
.secondary-cell {
  font-size: var(--text-sm);
  color: var(--ink-muted);
  margin-top: 2px;
}
.rec-summary {
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  background: var(--bg-page);
  border-radius: 8px;
  font-size: 13.5px;
  color: var(--ink-secondary);
}
</style>
