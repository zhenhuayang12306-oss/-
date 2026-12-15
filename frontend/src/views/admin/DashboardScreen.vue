<template>
  <div class="screen-root" :class="{ 'light-mode': isLight }">
    <!-- Single-line architectural top bar (zero fake LIVE dots, zero button walls) -->
    <header class="screen-header">
      <div class="brand-left">
        <router-link to="/portal" class="screen-wordmark">时邻</router-link>
        <span class="header-divider" aria-hidden="true"></span>
        <h1>老龄居家互助态势大屏</h1>
      </div>

      <div class="controls">
        <el-select
          v-model="selectedGridId"
          clearable
          placeholder="全社区网格"
          size="default"
          style="width: 210px"
          @change="loadAll(false)"
        >
          <el-option v-for="g in grids" :key="g.id" :label="g.gridName" :value="g.id" />
        </el-select>

        <!-- Connected segmented theme toggle -->
        <div class="theme-segment" role="radiogroup" aria-label="大屏色彩模式">
          <button type="button" :class="{ active: !isLight }" @click="setLight(false)">深色大屏</button>
          <button type="button" :class="{ active: isLight }" @click="setLight(true)">浅色投影</button>
        </div>

        <button type="button" class="ctrl-btn" :disabled="loading" @click="loadAll(true)">
          {{ loading ? '同步中...' : '刷新' }}
        </button>
        <button type="button" class="ctrl-btn is-primary" @click="$router.push('/admin/elders')">
          进入管理后台
        </button>
      </div>
    </header>

    <!-- Single hairline-divided KPI band (Vercel / Linear Analytics aesthetic) -->
    <section class="kpi-band num-tabular" aria-label="核心运行指标">
      <div class="kpi-cell">
        <span class="kpi-label">社区在册老人</span>
        <div class="kpi-value">{{ overview.totalElders || 0 }}<small>人</small></div>
        <span class="kpi-foot">含无手机独立档案 {{ overview.noPhoneElders || 0 }} 人</span>
      </div>
      <div class="kpi-cell">
        <span class="kpi-label">累计完成助老工单</span>
        <div class="kpi-value is-accent">{{ overview.completedOrders || 0 }}<small>单</small></div>
        <span class="kpi-foot">公海待接 {{ overview.poolOrders || 0 }} 单，异常待核 {{ overview.pendingReviewOrders || 0 }} 单</span>
      </div>
      <div class="kpi-cell">
        <span class="kpi-label">平均接单响应时长</span>
        <div class="kpi-value">{{ overview.avgResponseMinutes || 0 }}<small>分钟</small></div>
        <span class="kpi-foot">准时履约 {{ sla.onTimeRate || 0 }}%，满意度 {{ sla.avgSatisfaction || 4.8 }} 星</span>
      </div>
      <div class="kpi-cell">
        <span class="kpi-label">时间银行流通总量</span>
        <div class="kpi-value is-accent">{{ overview.totalCirculatingCoins || 0 }}<small>币</small></div>
        <span class="kpi-foot">累计志愿荣誉工时 {{ overview.totalVolunteerHours || 0 }} 小时</span>
      </div>
    </section>

    <!-- Crisp 1px hairline analytics grid -->
    <section class="charts-grid">
      <article class="panel">
        <div class="panel-head">
          <h2>老龄人口照护结构</h2>
          <span class="panel-meta">独居与失能分级</span>
        </div>
        <div ref="elderChartRef" class="chart-box"></div>
      </article>

      <article class="panel panel-wide">
        <div class="panel-head">
          <h2>近六个月工单趋势与完单率</h2>
          <span class="panel-meta">按服务类目堆叠统计</span>
        </div>
        <div ref="trendChartRef" class="chart-box"></div>
      </article>

      <article class="panel">
        <div class="panel-head">
          <h2>网格工单密度分布</h2>
          <span class="panel-meta">老人基数对比工单量</span>
        </div>
        <div ref="heatChartRef" class="chart-box"></div>
      </article>

      <article class="panel">
        <div class="panel-head">
          <h2>服务满意度评价分布</h2>
          <span class="panel-meta num-tabular">异常拦截率 {{ sla.anomalyInterceptRate || 0 }}%</span>
        </div>
        <div ref="slaChartRef" class="chart-box"></div>
      </article>

      <article class="panel">
        <div class="panel-head">
          <h2>活跃志愿者工时榜</h2>
          <span class="panel-meta num-tabular">亲情转赠 {{ rank.familyTransferCoins || 0 }} 币</span>
        </div>
        <div ref="rankChartRef" class="chart-box"></div>
      </article>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref, nextTick } from 'vue'
import * as echarts from 'echarts'
import { dashboardApi, systemApi } from '@/api'

const loading = ref(false)
const isLight = ref(false)
const grids = ref<any[]>([])
const selectedGridId = ref<number | undefined>(undefined)
const overview = ref<any>({})
const sla = ref<any>({})
const rank = ref<any>({})

let cachedPayload: any = {}

const elderChartRef = ref<HTMLElement>()
const trendChartRef = ref<HTMLElement>()
const heatChartRef = ref<HTMLElement>()
const slaChartRef = ref<HTMLElement>()
const rankChartRef = ref<HTMLElement>()
const charts: echarts.ECharts[] = []

// Restrained modern data visualization palette (Alpine Jade + Architectural Slate + Cobalt + Subtle Amber)
const PALETTE_DARK = ['#2BB58D', '#5B8DEF', '#8BA2B9', '#D99B38', '#4EA8DE']
const PALETTE_LIGHT = ['#0C5A46', '#2563EB', '#64748B', '#B45309', '#0284C7']

function colors() {
  return {
    palette: isLight.value ? PALETTE_LIGHT : PALETTE_DARK,
    text: isLight.value ? '#334155' : '#CBD5E1',
    muted: isLight.value ? '#64748B' : '#8593A6',
    split: isLight.value ? '#E6EAF0' : 'rgba(148, 163, 184, 0.12)',
    accent: isLight.value ? '#0C5A46' : '#2BB58D',
    rate: isLight.value ? '#B45309' : '#E5A93C',
    tooltipBg: isLight.value ? '#FFFFFF' : '#131A22',
    tooltipBorder: isLight.value ? '#E2E6ED' : '#253140',
    tooltipText: isLight.value ? '#0F172A' : '#F1F5F9'
  }
}

function initOrGet(el?: HTMLElement) {
  if (!el) return null
  const existing = echarts.getInstanceByDom(el)
  if (existing) return existing
  const inst = echarts.init(el)
  charts.push(inst)
  return inst
}

function setLight(val: boolean) {
  if (isLight.value === val) return
  isLight.value = val
  renderAllCharts()
}

function renderAllCharts() {
  if (!cachedPayload.es) return
  renderElderChart(cachedPayload.es)
  renderTrendChart(cachedPayload.tr)
  renderHeatChart(cachedPayload.hm)
  renderSlaChart(cachedPayload.sm)
  renderRankChart(cachedPayload.vr)
  requestAnimationFrame(() => charts.forEach((c) => c.resize()))
}

async function loadAll(refresh = false) {
  loading.value = true
  try {
    const params: any = { refresh }
    if (selectedGridId.value) params.gridId = selectedGridId.value

    const [ov, es, tr, hm, sm, vr]: any = await Promise.all([
      dashboardApi.overview(params),
      dashboardApi.elderStructure(params),
      dashboardApi.orderTrend(params),
      dashboardApi.gridHeatmap({ refresh }),
      dashboardApi.slaMetrics(params),
      dashboardApi.volunteerRank({ refresh })
    ])
    overview.value = ov.data || {}
    sla.value = sm.data || {}
    rank.value = vr.data || {}
    cachedPayload = { es: es.data, tr: tr.data, hm: hm.data, sm: sm.data, vr: vr.data }

    await nextTick()
    renderAllCharts()
  } finally {
    loading.value = false
  }
}

function renderElderChart(data: any) {
  const c = initOrGet(elderChartRef.value)
  if (!c) return
  const th = colors()
  c.setOption({
    color: th.palette,
    tooltip: {
      trigger: 'item',
      backgroundColor: th.tooltipBg,
      borderColor: th.tooltipBorder,
      textStyle: { color: th.tooltipText, fontSize: 13 },
      formatter: '{b}: {c} 人 ({d}%)'
    },
    legend: { bottom: 0, left: 'center', itemWidth: 10, itemHeight: 10, textStyle: { color: th.text, fontSize: 12 } },
    series: [{
      type: 'pie',
      center: ['50%', '41%'],
      radius: ['36%', '58%'],
      avoidLabelOverlap: true,
      itemStyle: { borderRadius: 4, borderWidth: 2, borderColor: isLight.value ? '#ffffff' : '#11161d' },
      label: { color: th.text, fontSize: 12, formatter: '{b}\n{c}人', overflow: 'none' },
      labelLine: { length: 6, length2: 6 },
      data: data?.careGroups || []
    }]
  }, true)
}

function renderTrendChart(data: any) {
  const c = initOrGet(trendChartRef.value)
  if (!c) return
  const th = colors()
  const seriesMap = data?.series || {}
  const barSeries = Object.keys(seriesMap).map((k) => ({
    name: k,
    type: 'bar',
    stack: 'orders',
    barMaxWidth: 22,
    data: seriesMap[k]
  }))
  c.setOption({
    color: th.palette,
    tooltip: {
      trigger: 'axis',
      backgroundColor: th.tooltipBg,
      borderColor: th.tooltipBorder,
      textStyle: { color: th.tooltipText, fontSize: 13 }
    },
    legend: { top: 0, left: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: th.text, fontSize: 12 } },
    grid: { left: 10, right: 12, top: 56, bottom: 10, containLabel: true },
    xAxis: { type: 'category', data: data?.months || [], axisLine: { lineStyle: { color: th.split } }, axisLabel: { color: th.muted, fontSize: 12 } },
    yAxis: [
      { type: 'value', name: '工单数', nameTextStyle: { color: th.muted, fontSize: 12 }, axisLabel: { color: th.muted, fontSize: 12 }, splitLine: { lineStyle: { color: th.split } } },
      { type: 'value', name: '完单率%', max: 100, nameTextStyle: { color: th.rate, fontSize: 12 }, axisLabel: { color: th.rate, fontSize: 12 }, splitLine: { show: false } }
    ],
    series: [
      ...barSeries,
      { name: '完单率%', type: 'line', yAxisIndex: 1, smooth: 0.25, symbolSize: 6, lineStyle: { width: 2 }, data: data?.completionRates || [], itemStyle: { color: th.rate } }
    ]
  }, true)
}

function renderHeatChart(data: any) {
  const c = initOrGet(heatChartRef.value)
  if (!c) return
  const th = colors()
  const list = data?.grids || []
  c.setOption({
    tooltip: {
      backgroundColor: th.tooltipBg,
      borderColor: th.tooltipBorder,
      textStyle: { color: th.tooltipText, fontSize: 13 },
      formatter: (p: any) => {
        const d = p.data
        return `${d.gridName}<br/>在册老人：${d.elderCount} 人<br/>历史工单：${d.orderCount} 单<br/>待处理/异常：${d.activeAlertCount} 单`
      }
    },
    grid: { left: 14, right: 20, top: 38, bottom: 26, containLabel: true },
    xAxis: {
      name: '在册老人(人)',
      nameLocation: 'middle',
      nameGap: 22,
      nameTextStyle: { color: th.muted, fontSize: 12 },
      type: 'value',
      scale: true,
      axisLabel: { color: th.muted, fontSize: 12 },
      splitLine: { lineStyle: { color: th.split } }
    },
    yAxis: {
      name: '工单量',
      nameTextStyle: { color: th.muted, fontSize: 12 },
      type: 'value',
      scale: true,
      axisLabel: { color: th.muted, fontSize: 12 },
      splitLine: { lineStyle: { color: th.split } }
    },
    series: [{
      type: 'scatter',
      symbolSize: (val: any) => Math.max(28, Math.min(52, val[1] * 1.25)),
      label: { show: true, formatter: (p: any) => p.data.gridCode, color: '#ffffff', fontSize: 11, fontWeight: 600 },
      itemStyle: { color: th.accent, opacity: 0.9 },
      data: list.map((g: any) => ({ ...g, value: [g.elderCount, g.orderCount] }))
    }]
  }, true)
}

function renderSlaChart(data: any) {
  const c = initOrGet(slaChartRef.value)
  if (!c) return
  const th = colors()
  const dist = data?.ratingDistribution || []
  c.setOption({
    tooltip: {
      trigger: 'axis',
      backgroundColor: th.tooltipBg,
      borderColor: th.tooltipBorder,
      textStyle: { color: th.tooltipText, fontSize: 13 }
    },
    grid: { left: 10, right: 14, top: 20, bottom: 10, containLabel: true },
    xAxis: { type: 'category', data: dist.map((d: any) => d.star), axisLine: { lineStyle: { color: th.split } }, axisLabel: { color: th.text, fontSize: 12 } },
    yAxis: { type: 'value', axisLabel: { color: th.muted, fontSize: 12 }, splitLine: { lineStyle: { color: th.split } } },
    series: [{
      name: '评价单数',
      type: 'bar',
      barWidth: 24,
      itemStyle: { color: th.accent, borderRadius: [4, 4, 0, 0] },
      data: dist.map((d: any) => d.count)
    }]
  }, true)
}

function renderRankChart(data: any) {
  const c = initOrGet(rankChartRef.value)
  if (!c) return
  const th = colors()
  const top = [...(data?.topVolunteers || [])].reverse()
  c.setOption({
    tooltip: {
      trigger: 'axis',
      backgroundColor: th.tooltipBg,
      borderColor: th.tooltipBorder,
      textStyle: { color: th.tooltipText, fontSize: 13 }
    },
    grid: { left: 8, right: 20, top: 8, bottom: 10, containLabel: true },
    xAxis: { type: 'value', axisLabel: { color: th.muted, fontSize: 12 }, splitLine: { lineStyle: { color: th.split } } },
    yAxis: {
      type: 'category',
      data: top.map((v: any) => String(v.realName || '').replace(/\(.*?\)/g, '')),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: th.text, fontSize: 12 }
    },
    series: [{
      name: '累计荣誉工时(h)',
      type: 'bar',
      barWidth: 12,
      itemStyle: { color: th.accent, borderRadius: [0, 4, 4, 0] },
      data: top.map((v: any) => v.totalVolunteerHours)
    }]
  }, true)
}

function handleResize() {
  charts.forEach((c) => c.resize())
}

onMounted(async () => {
  const gRes: any = await systemApi.listGrids()
  grids.value = gRes.data || []
  await loadAll(false)
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.screen-root {
  min-height: 100vh;
  width: 100%;
  overflow-x: hidden;
  background: #0b0f14;
  color: #f1f5f9;
  padding: 20px 28px 28px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  transition: background-color 220ms var(--ease-out), color 220ms var(--ease-out);
}

.screen-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding-bottom: 16px;
  border-bottom: 1px solid #1e2733;
}

.brand-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.screen-wordmark {
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #f8fafc;
  text-decoration: none;
}

.header-divider {
  width: 1px;
  height: 18px;
  background: #2b3748;
}

.brand-left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #cbd5e1;
}

.controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.screen-root:not(.light-mode) :deep(.el-select__wrapper) {
  background-color: #141b24;
  box-shadow: 0 0 0 1px #243040 inset;
  color: #f1f5f9;
}

.screen-root:not(.light-mode) :deep(.el-select__placeholder) {
  color: #94a3b8;
}

.screen-root:not(.light-mode) :deep(.el-select__selected-item) {
  color: #f1f5f9;
}

.screen-root.light-mode :deep(.el-select__placeholder) {
  color: #475569;
}

.theme-segment {
  display: inline-flex;
  padding: 3px;
  border-radius: 8px;
  background: #141b24;
  border: 1px solid #243040;
}

.theme-segment button {
  appearance: none;
  border: none;
  background: transparent;
  color: #94a3b8;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  padding: 6px 12px;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), color 150ms var(--ease-out);
}

.theme-segment button.active {
  background: #233041;
  color: #f8fafc;
  font-weight: 600;
}

.ctrl-btn {
  appearance: none;
  border: 1px solid #243040;
  background: #141b24;
  color: #e2e8f0;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  padding: 8px 14px;
  border-radius: 8px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), border-color 150ms var(--ease-out);
}

.ctrl-btn:hover {
  background: #1c2633;
  border-color: #34445a;
}

.ctrl-btn.is-primary {
  background: #2bb58d;
  border-color: #2bb58d;
  color: #061410;
  font-weight: 700;
}

.ctrl-btn.is-primary:hover {
  background: #37c89e;
}

/* Single Hairline KPI Band */
.kpi-band {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  background: #11161d;
  border: 1px solid #1e2733;
  border-radius: 12px;
  overflow: hidden;
}

.kpi-cell {
  padding: 18px 22px;
  border-right: 1px solid #1e2733;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.kpi-cell:last-child {
  border-right: none;
}

.kpi-label {
  font-size: 13px;
  color: #8593a6;
  font-weight: 500;
}

.kpi-value {
  font-size: 32px;
  font-weight: 700;
  letter-spacing: -0.03em;
  color: #f8fafc;
  line-height: 1.1;
}

.kpi-value.is-accent {
  color: #2bb58d;
}

.kpi-value small {
  font-size: 13.5px;
  font-weight: 500;
  color: #8593a6;
  margin-left: 4px;
}

.kpi-foot {
  font-size: 13px;
  color: #94a3b8;
}

/* Hairline Charts Grid */
.charts-grid {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.panel {
  min-width: 0;
  background: #11161d;
  border: 1px solid #1e2733;
  border-radius: 12px;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
}

.panel-wide {
  grid-column: span 2;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 12px;
}

.panel-head h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #f1f5f9;
}

.panel-meta {
  font-size: 13px;
  color: #8593a6;
  white-space: nowrap;
}

.chart-box {
  width: 100%;
  height: 266px;
  min-width: 0;
}

/* Crisp Gallery Light Projection Mode */
.screen-root.light-mode {
  background: var(--bg-page);
  color: var(--ink-primary);
}

.screen-root.light-mode .screen-header {
  border-bottom-color: var(--line);
}

.screen-root.light-mode .screen-wordmark {
  color: var(--ink-primary);
}

.screen-root.light-mode .header-divider {
  background: var(--line-strong);
}

.screen-root.light-mode .brand-left h1 {
  color: var(--ink-secondary);
}

.screen-root.light-mode .theme-segment {
  background: var(--bg-subtle);
  border-color: var(--line);
}

.screen-root.light-mode .theme-segment button {
  color: var(--ink-secondary);
}

.screen-root.light-mode .theme-segment button.active {
  background: #ffffff;
  color: var(--ink-primary);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.08);
}

.screen-root.light-mode .ctrl-btn {
  background: #ffffff;
  border-color: var(--line);
  color: var(--ink-primary);
}

.screen-root.light-mode .ctrl-btn:hover {
  background: var(--bg-hover);
}

.screen-root.light-mode .ctrl-btn.is-primary {
  background: var(--accent);
  border-color: var(--accent);
  color: #ffffff;
}

.screen-root.light-mode .kpi-band,
.screen-root.light-mode .panel {
  background: #ffffff;
  border-color: var(--line);
}

.screen-root.light-mode .kpi-cell {
  border-right-color: var(--line);
}

.screen-root.light-mode .kpi-value {
  color: var(--ink-primary);
}

.screen-root.light-mode .kpi-value.is-accent {
  color: var(--accent);
}

.screen-root.light-mode .kpi-label,
.screen-root.light-mode .kpi-foot,
.screen-root.light-mode .kpi-value small,
.screen-root.light-mode .panel-meta {
  color: var(--ink-muted);
}

.screen-root.light-mode .panel-head h2 {
  color: var(--ink-primary);
}

@media (max-width: 1120px) {
  .kpi-band {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .kpi-cell {
    border-bottom: 1px solid #1e2733;
  }
  .charts-grid {
    grid-template-columns: 1fr;
  }
  .panel-wide {
    grid-column: span 1;
  }
}
</style>
