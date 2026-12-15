<template>
  <section class="workspace-sheet">
    <div class="workspace-head">
      <div>
        <h1 class="workspace-title">老人健康档案库</h1>
        <p class="workspace-desc">
          {{ auth.isAdmin ? '默认分级脱敏展示，管理员申请查看明文将强制留痕审计' : '当前已启用网格数据隔离，仅本网格老人可见完整联系方式' }}
        </p>
      </div>
      <div class="workspace-toolbar">
        <el-select v-model="query.gridId" clearable placeholder="全部社区网格" style="width: 215px" @change="loadData">
          <el-option v-for="g in grids" :key="g.id" :label="g.gridName" :value="g.id" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="搜索老人姓名" clearable style="width: 165px" @keyup.enter="loadData" />
        <el-button @click="loadData">查询</el-button>
        <el-button type="primary" @click="createVisible = true">新增建档</el-button>
      </div>
    </div>

    <div class="metric-band num-tabular">
      <div class="metric-cell">
        <span class="metric-label">当前筛选在册老人</span>
        <span class="metric-value">{{ total }}</span>
        <span class="metric-note">支持无智能手机纯档案与后期认领</span>
      </div>
      <div class="metric-cell">
        <span class="metric-label">隐私保护状态</span>
        <span class="metric-value is-accent" style="font-size: 18px">
          {{ auth.isAdmin ? '默认脱敏与强审计明文' : '网格数据隔离生效中' }}
        </span>
        <span class="metric-note">敏感字段查阅记录不可删改</span>
      </div>
    </div>

    <el-table :data="records" v-loading="loading" class="modern-table" style="width: 100%">
      <el-table-column label="老人信息" min-width="180">
        <template #default="{ row }">
          <div class="primary-cell">{{ row.name }}，{{ row.age }} 岁</div>
          <div class="secondary-cell">
            {{ disabilityText(row.disabilityLevel) }}
            <template v-if="row.isSolitary === 1"> · 独居</template>
            · {{ row.hasLoginAccount ? '已认领账号' : '无手机纯档案' }}
          </div>
        </template>
      </el-table-column>

      <el-table-column label="身份与联系" min-width="195">
        <template #default="{ row }">
          <div class="num-tabular">{{ row.idCard }}</div>
          <div class="secondary-cell num-tabular">{{ row.phone || '无绑定手机号' }}</div>
        </template>
      </el-table-column>

      <el-table-column label="所属网格与门牌" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <div>{{ row.buildingName }} {{ row.roomNo }}</div>
          <div class="secondary-cell">{{ row.gridName }}</div>
        </template>
      </el-table-column>

      <el-table-column prop="chronicDiseases" label="慢病照护备注" min-width="150" show-overflow-tooltip />

      <el-table-column label="时间账户" width="135">
        <template #default="{ row }">
          <div class="num-tabular">补贴 {{ row.monthlySubsidyBalance ?? 0 }} 币</div>
          <div class="secondary-cell num-tabular">余额 {{ row.timeCoinBalance ?? 0 }} 币</div>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="165">
        <template #default="{ row }">
          <div class="action-links">
            <el-button v-if="auth.isAdmin" link type="danger" @click="openUnmask(row)">查看明文</el-button>
            <el-button v-if="!row.hasLoginAccount" link type="primary" @click="openClaim(row)">认领账号</el-button>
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

  <!-- 新增无手机老人建档弹窗 -->
  <el-dialog v-model="createVisible" title="新增老人健康档案" width="540px">
    <div style="max-height: 68vh; overflow-y: auto; padding-right: 6px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="110px">
        <el-form-item label="老人姓名" prop="name"><el-input v-model="createForm.name" /></el-form-item>
        <el-form-item label="出生日期" prop="birthDate"><el-date-picker v-model="createForm.birthDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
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

  <!-- 管理员申请查看敏感明文（强审计） -->
  <el-dialog v-model="unmaskVisible" title="申请查看敏感健康数据明文" width="520px">
    <el-alert
      type="warning"
      :closable="false"
      style="margin-bottom: 14px"
      title="本次明文查阅将强制记录您的账号、来源 IP、查阅时间与业务事由，审计日志不可删除。"
    />
    <el-form v-if="!unmaskResult" label-width="95px">
      <el-form-item label="目标老人">{{ targetRow?.name }}（档案 #{{ targetRow?.id }}）</el-form-item>
      <el-form-item label="查阅事由" required>
        <el-input v-model="unmaskReason" type="textarea" rows="3" placeholder="请输入至少 4 字业务核查事由" />
      </el-form-item>
    </el-form>
    <el-descriptions v-else :column="1" border label-width="115px">
      <el-descriptions-item label="审计流水号">#{{ unmaskResult.auditLogId }}（已强制落库）</el-descriptions-item>
      <el-descriptions-item label="老人姓名">{{ unmaskResult.name }}</el-descriptions-item>
      <el-descriptions-item label="身份证明文">{{ unmaskResult.idCard }}</el-descriptions-item>
      <el-descriptions-item label="联系电话明文">{{ unmaskResult.phone }}</el-descriptions-item>
      <el-descriptions-item label="详细门牌明文">{{ unmaskResult.gridName }} {{ unmaskResult.buildingName }} {{ unmaskResult.roomNo }}</el-descriptions-item>
      <el-descriptions-item label="慢病照护备注">{{ unmaskResult.chronicDiseases }}</el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <el-button @click="unmaskVisible = false">关闭</el-button>
      <el-button v-if="!unmaskResult" type="danger" @click="submitUnmask">提交审计并查看明文</el-button>
    </template>
  </el-dialog>

  <!-- 无手机老人认领登录账号 -->
  <el-dialog v-model="claimVisible" title="无手机老人认领登录账号" width="440px">
    <el-form label-width="95px">
      <el-form-item label="目标老人">{{ targetRow?.name }}</el-form-item>
      <el-form-item label="绑定手机号" required><el-input v-model="claimPhone" placeholder="请输入 11 位手机号" /></el-form-item>
      <el-form-item label="登录账号"><el-input v-model="claimUsername" placeholder="留空自动生成 elder_ID" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="claimVisible = false">取消</el-button>
      <el-button type="primary" @click="submitClaim">确认认领</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { elderApi, systemApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const records = ref<any[]>([])
const total = ref(0)
const grids = ref<any[]>([])
const query = reactive({ pageNum: 1, pageSize: 12, gridId: undefined as number | undefined, keyword: '' })

const createVisible = ref(false)
const createFormRef = ref<any>(null)
const createForm = reactive<any>({
  name: '', birthDate: '1945-06-01', idCard: '', phone: '',
  gridId: 1, buildingId: 1, roomNo: '', isSolitary: 1, disabilityLevel: 0, chronicDiseases: ''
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

async function loadData() {
  loading.value = true
  try {
    const res: any = await elderApi.list(query)
    records.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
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
  const gRes: any = await systemApi.listGrids()
  grids.value = gRes.data || []
  await loadData()
})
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
.action-links {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: nowrap;
}
.action-links :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
