<template>
  <section class="workspace-sheet">
    <div class="workspace-head">
      <div>
        <h1 class="workspace-title">异常工单人工复核</h1>
        <p class="workspace-desc">地理围栏偏离、服务时长异常或低星评价工单已自动拦截并暂停结算</p>
      </div>
      <div class="workspace-toolbar">
        <div class="segmented-control" role="tablist" aria-label="复核筛选">
          <button type="button" :class="{ active: decisionFilter === 'PENDING' }" @click="setFilter('PENDING')">待人工复核</button>
          <button type="button" :class="{ active: decisionFilter === '' }" @click="setFilter('')">全部记录</button>
        </div>
      </div>
    </div>

    <el-table :data="records" v-loading="loading" class="modern-table" style="width: 100%">
      <el-table-column label="工单与服务人员" min-width="210">
        <template #default="{ row }">
          <div class="primary-cell num-tabular">{{ row.orderNo }} · {{ row.categoryName }}</div>
          <div class="secondary-cell">老人 {{ row.elderName }}，志愿者 {{ row.volunteerName }}</div>
        </template>
      </el-table-column>

      <el-table-column label="触发风控原因" min-width="180">
        <template #default="{ row }">
          <span class="risk-text">{{ parseRiskTags(row.riskReasons).join(' · ') }}</span>
        </template>
      </el-table-column>

      <el-table-column label="实测与预估时长" width="135">
        <template #default="{ row }">
          <span class="num-tabular">{{ row.actualMinutes ?? '-' }} 分钟 / {{ row.estimatedHours }} 小时</span>
        </template>
      </el-table-column>

      <el-table-column label="水印现场照" width="110">
        <template #default="{ row }">
          <el-image
            v-if="firstPhoto(row)"
            :src="firstPhoto(row)"
            :preview-src-list="[firstPhoto(row)]"
            preview-teleported
            fit="cover"
            style="width: 68px; height: 44px; border-radius: 6px; border: 1px solid var(--line)"
          />
          <span v-else class="secondary-cell">无照片</span>
        </template>
      </el-table-column>

      <el-table-column label="复核状态" width="120">
        <template #default="{ row }">
          <span class="status-inline" :class="row.anomalyReview?.decision === 'PENDING' ? 'warn' : 'ok'">
            {{ reviewDecisionLabel(row.anomalyReview?.decision || row.status) }}
          </span>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="115">
        <template #default="{ row }">
          <el-button v-if="row.status === 'REVIEW_REQUIRED' && auth.isAdmin" link type="primary" @click="openDecide(row)">
            人工裁定
          </el-button>
          <span v-else class="secondary-cell">已处理</span>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="decideVisible" title="居委会管理员异常工单裁定" width="600px" top="6vh">
    <div style="max-height: 74vh; overflow-y: auto; padding-right: 4px">
      <div v-if="currentRow" style="margin-bottom: 16px">
        <el-descriptions :column="2" border size="small" label-width="110px">
          <el-descriptions-item label="工单编号">{{ currentRow.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="触发风控">
            <span class="risk-text">{{ parseRiskTags(currentRow.riskReasons).join(' · ') }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="预估时间币">{{ currentRow.estimatedCoins }} 币</el-descriptions-item>
          <el-descriptions-item label="实际时长">{{ currentRow.actualMinutes }} 分钟</el-descriptions-item>
          <el-descriptions-item label="围栏校验距离" :span="2">
            {{ latestDistance(currentRow) }} 米（标准阈值不超过 200 米）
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
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { orderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { parseRiskTags, reviewDecisionLabel } from '@/utils/formatters'

const auth = useAuthStore()
const loading = ref(false)
const records = ref<any[]>([])
const decisionFilter = ref('PENDING')

const decideVisible = ref(false)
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

function latestDistance(row: any) {
  const logs = row.fulfillmentLogs || []
  return logs.length ? logs[logs.length - 1].distanceMeters : '-'
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await orderApi.listReviews({ decision: decisionFilter.value || undefined, pageNum: 1, pageSize: 30 })
    records.value = res.data?.records || []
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
.risk-text {
  color: var(--status-danger);
  font-size: var(--text-sm);
  font-weight: 600;
}
</style>
