<template>
  <div ref="pageRef" class="elder-page">
    <!-- Bento KPI Strip（前 3 张可点击快捷筛选，第 4 张为纯状态护盾卡片不可点击） -->
    <div class="bento-kpi-grid num-tabular" data-tour="elders-kpi">
      <button
        type="button"
        class="bento-kpi is-clickable reveal-card"
        :class="{ 'is-selected': activeCareFilter === 'ALL' && !activeBuildingFilter }"
        @click="resetAllQuickFilters"
      >
        <div class="kpi-top">
          <span class="kpi-label">当前筛选在册老人</span>
          <span class="kpi-icon is-blue"><PhUsersThree :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.total }}<small>位</small></div>
        <div class="kpi-sub kpi-sub--action">点击查看全部在册档案 →</div>
      </button>

      <button
        type="button"
        class="bento-kpi is-clickable reveal-card"
        :class="{ 'is-selected': activeCareFilter === 'FOCUS' }"
        @click="setCareFilter(activeCareFilter === 'FOCUS' ? 'ALL' : 'FOCUS')"
      >
        <div class="kpi-top">
          <span class="kpi-label">{{ isQuickFiltered ? '命中独居 / 失能照护' : '当前页独居 / 失能' }}</span>
          <span class="kpi-icon is-amber"><PhHeartbeat :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.focus }}<small>位</small></div>
        <div class="kpi-sub kpi-sub--action">点击一键筛选重点照护对象 →</div>
      </button>

      <button
        type="button"
        class="bento-kpi is-clickable reveal-card"
        :class="{ 'is-selected': activeCareFilter === 'NO_PHONE' }"
        @click="setCareFilter(activeCareFilter === 'NO_PHONE' ? 'ALL' : 'NO_PHONE')"
      >
        <div class="kpi-top">
          <span class="kpi-label">{{ isQuickFiltered ? '命中无手机纯档案' : '当前页无手机档案' }}</span>
          <span class="kpi-icon is-indigo"><PhDeviceMobileSlash :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-val">{{ animStats.noPhone }}<small>位</small></div>
        <div class="kpi-sub kpi-sub--action">点击一键筛选待认领档案 →</div>
      </button>

      <article class="bento-kpi is-shield is-static reveal-card">
        <div class="kpi-top">
          <span class="kpi-label">分级隐私脱敏护盾</span>
          <span class="kpi-icon is-emerald"><PhShieldCheck :size="20" weight="duotone" /></span>
        </div>
        <div class="kpi-status">
          {{ auth.isAdmin ? '强审计明文放行' : '本网格数据隔离中' }}
        </div>
        <div class="kpi-sub">
          {{ auth.isAdmin ? '状态说明：列表默认脱敏，明文查阅强制留痕' : '状态说明：仅本网格可见完整联系，跨网自动脱敏' }}
        </div>
      </article>
    </div>

    <!-- Main Archive Sheet -->
    <section class="workspace-sheet reveal-card">
      <div class="workspace-head" data-tour="elders-head">
        <div>
          <h1 class="workspace-title">老人健康档案库</h1>
          <p class="workspace-desc">
            {{
              auth.isAdmin
                ? '全社区老龄健康档案台账，@Sensitive 动态序列化器已接管身份证、电话与门牌脱敏'
                : '默认聚焦您归属的责任网格，支持跨网格检索（跨网格敏感字段自动保持星号脱敏）'
            }}
          </p>
        </div>
        <div class="workspace-toolbar">
          <el-select v-model="query.gridId" clearable placeholder="全部社区网格" style="width: 205px" @change="handleSearch">
            <el-option v-for="g in grids" :key="g.id" :label="g.gridName" :value="g.id" />
          </el-select>
          <el-input
            v-model="query.keyword"
            placeholder="搜索老人姓名"
            clearable
            style="width: 170px"
            @keyup.enter="handleSearch"
          />
          <el-button @click="handleSearch">
            <PhMagnifyingGlass :size="15" style="margin-right: 5px" />查询
          </el-button>
          <el-button type="primary" @click="openCreate">
            <PhUserPlus :size="15" style="margin-right: 5px" />新增建档
          </el-button>
        </div>
      </div>

      <!-- 照护人群快捷筛选胶囊（支持态势大屏一键带参下钻） -->
      <div class="care-filter-bar" data-tour="elders-filter">
        <span class="cf-label">照护人群快筛：</span>
        <div class="cf-pills">
          <button
            v-for="pill in careFilterOptions"
            :key="pill.key"
            type="button"
            class="cf-pill"
            :class="[pill.tone, { active: activeCareFilter === pill.key }]"
            @click="setCareFilter(pill.key)"
          >
            {{ pill.label }}
          </button>
        </div>
        <span v-if="activeBuildingFilter" class="cf-building-chip">
          所属楼栋：<strong>{{ activeBuildingFilter }}</strong>
          <button type="button" class="cf-b-close" aria-label="清除楼栋筛选" @click="clearBuildingFilter">×</button>
        </span>
        <span v-if="activeCareFilter !== 'ALL' || activeBuildingFilter" class="cf-active-hint num-tabular">
          当前筛选命中 <strong>{{ displayedRecords.length }}</strong> 位长辈
          <button type="button" class="cf-clear" @click="resetAllQuickFilters">清除筛选</button>
        </span>
      </div>

      <el-table :data="displayedRecords" v-loading="loading" class="modern-table" style="width: 100%">
        <el-table-column label="老人信息与照护标签" min-width="155">
          <template #default="{ row }">
            <div class="elder-cell-top">
              <span class="primary-cell">{{ row.name }}</span>
              <span class="age-pill num-tabular">{{ row.age }} 岁</span>
              <span v-if="row.isSolitary === 1" class="tag-pill is-amber">独居</span>
              <span v-if="row.disabilityLevel > 0" class="tag-pill is-red">{{ disabilityText(row.disabilityLevel) }}</span>
              <span v-else class="tag-pill is-slate">自理</span>
            </div>
            <div class="secondary-cell">
              <span :class="row.hasLoginAccount ? 'acct-claimed' : 'acct-pure'">
                {{ row.hasLoginAccount ? '已认领移动端账号' : '无智能手机纯档案' }}
              </span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="身份与联系（动态脱敏）" min-width="150">
          <template #default="{ row }">
            <div class="sensitive-line num-tabular">
              <PhLockSimple v-if="isMasked(row.idCard)" :size="14" class="lock-ic is-masked" />
              <PhLockOpen v-else :size="14" class="lock-ic is-open" />
              <span>{{ row.idCard }}</span>
            </div>
            <div class="sensitive-sub num-tabular">
              <PhLockSimple v-if="isMasked(row.phone)" :size="13" class="lock-ic is-masked" />
              <PhLockOpen v-else-if="row.phone" :size="13" class="lock-ic is-open" />
              <span>{{ row.phone || '无绑定手机号' }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="所属网格与门牌" min-width="135" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="primary-cell">{{ row.buildingName }} {{ row.roomNo }}</div>
            <div class="secondary-cell">{{ row.gridName }}</div>
          </template>
        </el-table-column>

        <el-table-column label="慢病照护备注" min-width="105" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="chronic-text">{{ row.chronicDiseases || '暂无特殊慢病备注' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="时间账户" width="110">
          <template #default="{ row }">
            <div class="coin-stack num-tabular">
              <span class="coin-pill is-sub">补贴 {{ row.monthlySubsidyBalance ?? 0 }} 币</span>
              <span class="coin-pill is-bal">余额 {{ row.timeCoinBalance ?? 0 }} 币</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="102">
          <template #default="{ row }">
            <div class="action-links">
              <el-button v-if="auth.isAdmin" link type="danger" @click="openUnmask(row)">
                <PhLockOpen :size="14" style="margin-right: 3px" />查看明文
              </el-button>
              <el-button v-if="!row.hasLoginAccount" link type="primary" @click="openClaim(row)">
                认领账号
              </el-button>
              <span v-if="!auth.isAdmin && row.hasLoginAccount" class="secondary-cell">已归档</span>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="sheet-footer">
        <span v-if="activeCareFilter !== 'ALL' || activeBuildingFilter" class="filter-page-summary num-tabular">
          当前筛选共命中 <strong>{{ displayedRecords.length }}</strong> 条记录
        </span>
        <el-pagination
          v-else
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </section>

    <!-- 新增无手机老人建档弹窗 -->
    <el-dialog v-model="createVisible" title="新增老人健康档案" width="540px">
      <div style="max-height: 68vh; overflow-y: auto; padding-right: 6px">
        <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="110px">
          <el-form-item label="老人姓名" prop="name"><el-input v-model="createForm.name" /></el-form-item>
          <el-form-item label="出生日期" prop="birthDate">
            <el-date-picker v-model="createForm.birthDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="身份证号" prop="idCard"><el-input v-model="createForm.idCard" /></el-form-item>
          <el-form-item label="联系电话"><el-input v-model="createForm.phone" placeholder="无手机可填座机或留空" /></el-form-item>
          <el-form-item label="所属网格" prop="gridId">
            <el-select v-model="createForm.gridId" style="width: 100%" @change="createForm.buildingId = undefined">
              <el-option v-for="g in grids" :key="g.id" :label="g.gridName" :value="g.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="所属楼栋" prop="buildingId">
            <el-select v-model="createForm.buildingId" style="width: 100%">
              <el-option v-for="b in currentGridBuildings" :key="b.id" :label="b.buildingName" :value="b.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="详细门牌" prop="roomNo"><el-input v-model="createForm.roomNo" placeholder="如 2单元502室" /></el-form-item>
          <el-form-item label="是否独居">
            <el-switch v-model="createForm.isSolitary" :active-value="1" :inactive-value="0" />
          </el-form-item>
          <el-form-item label="失能等级">
            <el-radio-group v-model="createForm.disabilityLevel">
              <el-radio :value="0">自理</el-radio>
              <el-radio :value="1">半失能</el-radio>
              <el-radio :value="2">全失能</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="慢病照护备注"><el-input v-model="createForm.chronicDiseases" type="textarea" /></el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">确认建档并开通账户</el-button>
      </template>
    </el-dialog>

    <!-- 管理员申请查看敏感明文（强审计仪式感弹窗） -->
    <el-dialog v-model="unmaskVisible" title="申请查看敏感健康数据明文" width="540px">
      <div class="audit-warning-banner">
        <PhShieldCheck :size="20" weight="duotone" class="aw-icon" />
        <span>本次明文查阅将强制记录您的操作账号、来源 IP、时间与业务事由，写入不可删改审计日志。</span>
      </div>

      <el-form v-if="!unmaskResult" label-width="95px">
        <el-form-item label="目标老人">
          <strong>{{ targetRow?.name }}</strong>（档案 #{{ targetRow?.id }}）
        </el-form-item>
        <el-form-item label="查阅事由" required>
          <el-input
            v-model="unmaskReason"
            type="textarea"
            :rows="3"
            placeholder="请输入至少 4 字业务核查事由（如：高龄独居老人紧急联络核实）"
          />
        </el-form-item>
      </el-form>

      <div v-else ref="unmaskPanelRef" class="unmask-result-panel">
        <div class="audit-seal unmask-item">
          <PhCheckCircle :size="20" weight="fill" />
          <div>
            <strong>审计流水号 #{{ unmaskResult.auditLogId }} 已强制落库</strong>
            <span>系统已临时放行以下敏感明文字段（仅本次会话展示）</span>
          </div>
        </div>
        <div class="unmask-grid">
          <div class="unmask-row unmask-item">
            <span>老人姓名</span>
            <strong>{{ unmaskResult.name }}</strong>
          </div>
          <div class="unmask-row unmask-item">
            <span>身份证明文</span>
            <strong class="num-tabular">{{ unmaskResult.idCard }}</strong>
          </div>
          <div class="unmask-row unmask-item">
            <span>联系电话明文</span>
            <strong class="num-tabular">{{ unmaskResult.phone || '无绑定手机号' }}</strong>
          </div>
          <div class="unmask-row unmask-item">
            <span>详细门牌明文</span>
            <strong>{{ unmaskResult.gridName }} {{ unmaskResult.buildingName }} {{ unmaskResult.roomNo }}</strong>
          </div>
          <div class="unmask-row unmask-item">
            <span>慢病照护备注</span>
            <strong>{{ unmaskResult.chronicDiseases || '无' }}</strong>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="unmaskVisible = false">关闭</el-button>
        <el-button v-if="!unmaskResult" type="danger" @click="submitUnmask">提交审计并放行明文</el-button>
      </template>
    </el-dialog>

    <!-- 无手机老人认领登录账号 -->
    <el-dialog v-model="claimVisible" title="无手机老人认领登录账号" width="440px">
      <el-form label-width="95px">
        <el-form-item label="目标老人"><strong>{{ targetRow?.name }}</strong></el-form-item>
        <el-form-item label="绑定手机号" required>
          <el-input v-model="claimPhone" placeholder="请输入 11 位手机号" />
        </el-form-item>
        <el-form-item label="登录账号">
          <el-input v-model="claimUsername" placeholder="留空自动生成 elder_ID" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="claimVisible = false">取消</el-button>
        <el-button type="primary" @click="submitClaim">确认认领</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  PhCheckCircle,
  PhDeviceMobileSlash,
  PhHeartbeat,
  PhLockOpen,
  PhLockSimple,
  PhMagnifyingGlass,
  PhShieldCheck,
  PhUserPlus,
  PhUsersThree
} from '@phosphor-icons/vue'
import { elderApi, systemApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const { staggerReveal, tweenNumbers } = useMotionPreference()

const careFilterOptions = [
  { key: 'ALL', label: '全部老人', tone: 'is-blue' },
  { key: 'FOCUS', label: '重点独居/失能', tone: 'is-amber' },
  { key: 'FULL_DISABLED', label: '全失能老人', tone: 'is-red' },
  { key: 'SEMI_DISABLED', label: '半失能老人', tone: 'is-amber' },
  { key: 'SOLITARY', label: '独居老人', tone: 'is-blue' },
  { key: 'AGE_80', label: '80岁及以上高龄', tone: 'is-indigo' },
  { key: 'NO_PHONE', label: '无手机纯档案', tone: 'is-indigo' }
] as const

type CareFilterKey = (typeof careFilterOptions)[number]['key']
const activeCareFilter = ref<CareFilterKey>('ALL')
const activeBuildingFilter = ref('')
const isQuickFiltered = computed(() => activeCareFilter.value !== 'ALL' || Boolean(activeBuildingFilter.value))

const displayedRecords = computed(() => {
  let list = records.value
  if (activeBuildingFilter.value) {
    list = list.filter((r) => String(r.buildingName || '') === activeBuildingFilter.value)
  }
  switch (activeCareFilter.value) {
    case 'FOCUS':
      return list.filter((r) => r.isSolitary === 1 || (r.disabilityLevel ?? 0) > 0)
    case 'FULL_DISABLED':
      return list.filter((r) => r.disabilityLevel === 2)
    case 'SEMI_DISABLED':
      return list.filter((r) => r.disabilityLevel === 1)
    case 'SOLITARY':
      return list.filter((r) => r.isSolitary === 1 && (r.disabilityLevel ?? 0) === 0)
    case 'AGE_80':
      return list.filter((r) => Number(r.age || 0) >= 80)
    case 'NO_PHONE':
      return list.filter((r) => !r.hasLoginAccount)
    default:
      return list
  }
})

function setCareFilter(key: CareFilterKey) {
  activeCareFilter.value = key
  const needFull = key !== 'ALL' || Boolean(activeBuildingFilter.value)
  if (needFull && query.pageSize < 200) {
    query.pageSize = 200
    query.pageNum = 1
    loadData()
  } else if (!needFull && query.pageSize !== 12) {
    query.pageSize = 12
    query.pageNum = 1
    loadData()
  }
  const nextQuery = { ...route.query }
  if (key === 'ALL') delete nextQuery.care
  else nextQuery.care = key
  router.replace({ query: nextQuery })
  syncKpiAnimation()
}

function clearBuildingFilter() {
  activeBuildingFilter.value = ''
  const nextQuery = { ...route.query }
  delete nextQuery.buildingName
  router.replace({ query: nextQuery })
  if (activeCareFilter.value === 'ALL' && query.pageSize !== 12) {
    query.pageSize = 12
    query.pageNum = 1
    loadData()
  } else {
    syncKpiAnimation()
  }
}

function resetAllQuickFilters() {
  activeBuildingFilter.value = ''
  const nextQuery = { ...route.query }
  delete nextQuery.buildingName
  delete nextQuery.care
  router.replace({ query: nextQuery })
  setCareFilter('ALL')
}

const pageRef = ref<HTMLElement | null>(null)
const unmaskPanelRef = ref<HTMLElement | null>(null)

const loading = ref(false)
const records = ref<any[]>([])
const total = ref(0)
const grids = ref<any[]>([])
const query = reactive({ pageNum: 1, pageSize: 12, gridId: undefined as number | undefined, keyword: '' })
const animStats = reactive({ total: 0, focus: 0, noPhone: 0 })

const createVisible = ref(false)
const createFormRef = ref<any>(null)
const createForm = reactive<any>({
  name: '',
  birthDate: '1945-06-01',
  idCard: '',
  phone: '',
  gridId: 1,
  buildingId: 1,
  roomNo: '',
  isSolitary: 1,
  disabilityLevel: 0,
  chronicDiseases: ''
})
const createRules = {
  name: [{ required: true, message: '请输入老人姓名', trigger: 'blur' }],
  birthDate: [{ required: true, message: '请选择出生日期', trigger: 'change' }],
  idCard: [{ required: true, message: '请输入身份证号', trigger: 'blur' }],
  gridId: [{ required: true, message: '请选择所属网格', trigger: 'change' }],
  buildingId: [{ required: true, message: '请选择所属楼栋', trigger: 'change' }],
  roomNo: [{ required: true, message: '请输入详细门牌', trigger: 'blur' }]
}
const currentGridBuildings = computed(() => {
  const g = grids.value.find((item) => item.id === createForm.gridId)
  return g?.buildings || []
})

const unmaskVisible = ref(false)
const unmaskReason = ref('')
const unmaskResult = ref<any>(null)
const targetRow = ref<any>(null)

const claimVisible = ref(false)
const claimPhone = ref('')
const claimUsername = ref('')

function disabilityText(level: number) {
  if (level === 2) return '全失能'
  if (level === 1) return '半失能'
  return '生活自理'
}

function isMasked(val?: string) {
  return Boolean(val && val.includes('*'))
}

function syncKpiAnimation() {
  const list = displayedRecords.value
  const hasFilter = activeCareFilter.value !== 'ALL' || Boolean(activeBuildingFilter.value)
  const displayTotal = hasFilter ? list.length : total.value
  const focusCount = list.filter((r) => r.isSolitary === 1 || r.disabilityLevel > 0).length
  const noPhoneCount = list.filter((r) => !r.hasLoginAccount).length
  tweenNumbers(animStats, { total: displayTotal, focus: focusCount, noPhone: noPhoneCount })
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await elderApi.list(query)
    records.value = res.data?.records || []
    total.value = res.data?.total || 0
    syncKpiAnimation()
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadData()
}

function openCreate() {
  if (!auth.isAdmin && auth.user?.gridId) {
    createForm.gridId = auth.user.gridId
    const bList = grids.value.find((g) => g.id === createForm.gridId)?.buildings || []
    createForm.buildingId = bList[0]?.id
  }
  createVisible.value = true
}

async function submitCreate() {
  await createFormRef.value?.validate()
  await elderApi.create(createForm)
  ElMessage.success('老人建档成功并已自动开通时间账户')
  createVisible.value = false
  loadData()
}

function openUnmask(row: any) {
  targetRow.value = row
  unmaskReason.value = ''
  unmaskResult.value = null
  unmaskVisible.value = true
}

async function submitUnmask() {
  if (unmaskReason.value.trim().length < 4) {
    ElMessage.warning('请填写至少 4 个字的查阅事由')
    return
  }
  const res: any = await elderApi.unmask(targetRow.value.id, { reason: unmaskReason.value.trim() })
  unmaskResult.value = res.data
  ElMessage.success('已记录审计日志并放行明文')
  await nextTick()
  staggerReveal(unmaskPanelRef.value, '.unmask-item', { y: 10, duration: 0.4, stagger: 0.05 })
}

function openClaim(row: any) {
  targetRow.value = row
  claimPhone.value = ''
  claimUsername.value = ''
  claimVisible.value = true
}

async function submitClaim() {
  if (!claimPhone.value.trim()) {
    ElMessage.warning('请输入绑定手机号')
    return
  }
  await elderApi.claim(targetRow.value.id, { phone: claimPhone.value.trim(), username: claimUsername.value.trim() })
  ElMessage.success('账号认领成功，密码默认 123456')
  claimVisible.value = false
  loadData()
}

onMounted(async () => {
  if (!auth.isAdmin && auth.user?.gridId) {
    query.gridId = auth.user.gridId
  } else if (route.query.gridId) {
    query.gridId = Number(route.query.gridId) || undefined
  }
  if (route.query.buildingName) {
    activeBuildingFilter.value = String(route.query.buildingName)
    query.pageSize = 200
  }
  const initCare = String(route.query.care || 'ALL').toUpperCase()
  if (careFilterOptions.some((o) => o.key === initCare)) {
    activeCareFilter.value = initCare as CareFilterKey
    if (activeCareFilter.value !== 'ALL') {
      query.pageSize = 200
    }
  }
  const gRes: any = await systemApi.listGrids()
  grids.value = gRes.data || []
  await loadData()
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-card')
})

watch(
  () => route.query.care,
  (val) => {
    const k = String(val || 'ALL').toUpperCase()
    if (careFilterOptions.some((o) => o.key === k)) {
      activeCareFilter.value = k as CareFilterKey
    }
  }
)
</script>

<style scoped>
.elder-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.bento-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.bento-kpi {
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

.bento-kpi.is-clickable {
  cursor: pointer;
  transition: transform 200ms var(--ease-out), border-color 200ms var(--ease-out), box-shadow 200ms var(--ease-out);
}

.bento-kpi.is-clickable:hover {
  transform: translateY(-2px);
  border-color: #1e40af;
  box-shadow: 0 10px 24px rgba(30, 64, 175, 0.09);
}

.bento-kpi.is-clickable.is-selected {
  border-color: #1e40af;
  box-shadow: 0 0 0 2px rgba(30, 64, 175, 0.14);
}

.bento-kpi.is-static {
  cursor: default;
}

.kpi-sub--action {
  color: #1e40af !important;
  font-weight: 600;
}

.cf-building-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  color: #1e40af;
  font-size: 12.5px;
}

.cf-b-close {
  appearance: none;
  border: none;
  background: transparent;
  color: #1e40af;
  font-size: 15px;
  font-weight: 700;
  line-height: 1;
  cursor: pointer;
  padding: 0 2px;
}

.bento-kpi.is-shield {
  background: linear-gradient(145deg, #ffffff 0%, #eff6ff 100%);
  border-color: rgba(30, 64, 175, 0.18);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.kpi-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-muted);
}

.kpi-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.kpi-icon.is-blue {
  background: #eff6ff;
  color: #1e40af;
}
.kpi-icon.is-amber {
  background: #fffbeb;
  color: #d97706;
}
.kpi-icon.is-indigo {
  background: #eef2ff;
  color: #4f46e5;
}
.kpi-icon.is-emerald {
  background: #ecfdf5;
  color: #059669;
}

.kpi-val {
  margin-top: 10px;
  font-size: 30px;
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

.kpi-status {
  margin-top: 12px;
  font-size: 18px;
  font-weight: 700;
  color: #1e40af;
  line-height: 1.25;
}

.kpi-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.elder-cell-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.care-filter-bar {
  padding: 12px 24px;
  border-bottom: 1px solid var(--line);
  background: #f8fafc;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.cf-label {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--ink-secondary);
}

.cf-pills {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  flex: 1;
}

.cf-pill {
  appearance: none;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--line-strong);
  background: #ffffff;
  color: var(--ink-secondary);
  cursor: pointer;
  transition: all 150ms var(--ease-out);
}

.cf-pill:hover {
  border-color: #1e40af;
  color: #1e40af;
}

.cf-pill.active.is-blue {
  background: #1e40af;
  border-color: #1e40af;
  color: #ffffff;
}
.cf-pill.active.is-red {
  background: #dc2626;
  border-color: #dc2626;
  color: #ffffff;
}
.cf-pill.active.is-amber {
  background: #d97706;
  border-color: #d97706;
  color: #ffffff;
}
.cf-pill.active.is-indigo {
  background: #4f46e5;
  border-color: #4f46e5;
  color: #ffffff;
}

.cf-active-hint {
  font-size: 12.5px;
  color: var(--ink-secondary);
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.cf-clear {
  appearance: none;
  border: none;
  background: transparent;
  color: #1e40af;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  text-decoration: underline;
}

.filter-page-summary {
  font-size: 13px;
  color: var(--ink-secondary);
}

.primary-cell {
  font-weight: 600;
  color: var(--ink-primary);
}

.age-pill {
  font-size: 12px;
  font-weight: 600;
  color: #334155;
  background: #f1f5f9;
  padding: 1px 7px;
  border-radius: 999px;
}

.tag-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 1px 7px;
  border-radius: 999px;
}

.tag-pill.is-amber {
  background: #fef3c7;
  color: #b45309;
}
.tag-pill.is-red {
  background: #fee2e2;
  color: #b91c1c;
}
.tag-pill.is-slate {
  background: #f1f5f9;
  color: #475569;
}

.secondary-cell {
  font-size: var(--text-sm);
  color: var(--ink-muted);
  margin-top: 3px;
}

.acct-claimed {
  color: #059669;
  font-weight: 500;
}

.acct-pure {
  color: #6366f1;
  font-weight: 500;
}

.sensitive-line {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13.5px;
  color: var(--ink-primary);
}

.sensitive-sub {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: var(--ink-muted);
  margin-top: 3px;
}

.lock-ic.is-masked {
  color: #d97706;
  flex-shrink: 0;
}

.lock-ic.is-open {
  color: #059669;
  flex-shrink: 0;
}

.chronic-text {
  font-size: 13px;
  color: var(--ink-secondary);
}

.coin-stack {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.coin-pill {
  display: inline-block;
  width: fit-content;
  font-size: 12px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
}

.coin-pill.is-sub {
  background: #eff6ff;
  color: #1e40af;
}

.coin-pill.is-bal {
  background: #fffbeb;
  color: #b45309;
}

.action-links {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
}

.action-links :deep(.el-button + .el-button) {
  margin-left: 0;
}

/* Privacy Unmask Ceremony */
.audit-warning-banner {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: 13px;
  line-height: 1.5;
  margin-bottom: 16px;
}

.aw-icon {
  color: #d97706;
  flex-shrink: 0;
  margin-top: 1px;
}

.unmask-result-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.audit-seal {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #065f46;
}

.audit-seal strong {
  display: block;
  font-size: 14px;
}

.audit-seal span {
  display: block;
  font-size: 12px;
  color: #047857;
  margin-top: 2px;
}

.unmask-grid {
  border: 1px solid var(--line);
  border-radius: 10px;
  overflow: hidden;
}

.unmask-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 11px 14px;
  border-bottom: 1px solid var(--line);
  background: #ffffff;
}

.unmask-row:last-child {
  border-bottom: none;
}

.unmask-row span {
  font-size: 13px;
  color: var(--ink-muted);
  flex-shrink: 0;
}

.unmask-row strong {
  font-size: 14px;
  color: var(--ink-primary);
  text-align: right;
}

@media (max-width: 1120px) {
  .bento-kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
