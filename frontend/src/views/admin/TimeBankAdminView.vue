<template>
  <section class="workspace-sheet">
    <div class="workspace-head">
      <div>
        <h1 class="workspace-title">时间银行与爱心驿站</h1>
        <p class="workspace-desc">集中处理居民 8 位物资核销码、驿站库存补货、困难公益补贴发放与不可篡改流水审计</p>
      </div>
      <div class="segmented-control" role="tablist" aria-label="时间银行功能切换">
        <button type="button" :class="{ active: activeTab === 'verify' }" @click="activeTab = 'verify'">爱心驿站核销台</button>
        <button type="button" :class="{ active: activeTab === 'items' }" @click="activeTab = 'items'">驿站物资目录</button>
        <button type="button" :class="{ active: activeTab === 'ledgers' }" @click="activeTab = 'ledgers'">补贴与账务流水</button>
      </div>
    </div>

    <!-- Tab 1: 爱心驿站核销台 -->
    <div v-if="activeTab === 'verify'">
      <div class="sub-bar">
        <span class="field-lbl">核销码</span>
        <el-input v-model="verifyCode" placeholder="输入居民 8 位核销码（如 DEMO8888）" style="width: 280px" @keyup.enter="doVerify" />
        <el-button type="primary" @click="doVerify">核销发放物资</el-button>
      </div>
      <el-table :data="exchanges" class="modern-table" style="width: 100%">
        <el-table-column prop="exchangeNo" label="兑换单号" min-width="160" show-overflow-tooltip />
        <el-table-column prop="itemName" label="兑换物资" min-width="180" show-overflow-tooltip />
        <el-table-column label="数量与耗币" width="125">
          <template #default="{ row }"><span class="num-tabular">{{ row.quantity }} 件 · {{ row.totalCoins }} 币</span></template>
        </el-table-column>
        <el-table-column label="8 位核销码" width="130">
          <template #default="{ row }"><strong class="verify-code num-tabular">{{ row.verifyCode }}</strong></template>
        </el-table-column>
        <el-table-column label="状态" width="105">
          <template #default="{ row }">
            <span class="status-inline" :class="row.status === 'VERIFIED' ? 'ok' : (row.status === 'CANCELLED' ? '' : 'warn')">
              {{ exchangeStatusLabel(row.status) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="兑换时间" width="150">
          <template #default="{ row }"><span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span></template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Tab 2: 驿站物资目录 -->
    <div v-else-if="activeTab === 'items'">
      <div v-if="auth.isAdmin" class="sub-bar" style="justify-content: flex-end">
        <el-button type="primary" @click="openItemDialog()">新增爱心物资</el-button>
      </div>
      <el-table :data="items" class="modern-table" style="width: 100%">
        <el-table-column prop="itemCode" label="编码" width="100" />
        <el-table-column prop="itemName" label="物资名称" min-width="165" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="115" />
        <el-table-column label="所需时间币" width="115">
          <template #default="{ row }"><span class="num-tabular">{{ row.requiredCoins }} 币</span></template>
        </el-table-column>
        <el-table-column prop="stock" label="库存" width="85" />
        <el-table-column prop="description" label="领取说明" min-width="175" show-overflow-tooltip />
        <el-table-column v-if="auth.isAdmin" label="操作" width="105">
          <template #default="{ row }">
            <el-button link type="primary" @click="openItemDialog(row)">编辑补货</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Tab 3: 困难公益补贴发放与不可篡改流水 -->
    <div v-else>
      <div v-if="auth.isAdmin" class="sub-bar">
        <span class="field-lbl">目标老人档案 ID</span>
        <el-input-number v-model="subsidyForm.elderId" :min="1" style="width: 115px" />
        <span class="field-lbl">追加补贴(币)</span>
        <el-input-number v-model="subsidyForm.amount" :min="5" :step="10" style="width: 125px" />
        <span class="field-lbl">事由</span>
        <el-input v-model="subsidyForm.remark" placeholder="困难补贴事由" style="width: 220px" />
        <el-button type="primary" @click="grantSubsidy">发放补贴</el-button>
      </div>
      <el-table :data="ledgers" class="modern-table" style="width: 100%">
        <el-table-column prop="bizNo" label="关联业务单号" min-width="150" show-overflow-tooltip />
        <el-table-column label="业务类型" width="110">
          <template #default="{ row }">{{ bizTypeLabel(row.bizType) }}</template>
        </el-table-column>
        <el-table-column label="资产维度" width="95">
          <template #default="{ row }">{{ assetTypeLabel(row.assetType) }}</template>
        </el-table-column>
        <el-table-column label="变动额" width="105">
          <template #default="{ row }">
            <strong
              class="num-tabular"
              :style="{ color: row.direction === 'IN' || row.direction === 'UNFREEZE' ? 'var(--status-ok)' : 'var(--status-danger)' }"
            >
              {{ directionLabel(row.direction) }} {{ row.amount }}
            </strong>
          </template>
        </el-table-column>
        <el-table-column label="余额变化" width="145">
          <template #default="{ row }"><span class="num-tabular">{{ row.balanceBefore }} → {{ row.balanceAfter }}</span></template>
        </el-table-column>
        <el-table-column prop="remark" label="流水摘要" min-width="180" show-overflow-tooltip />
        <el-table-column label="记账时间" width="145">
          <template #default="{ row }"><span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span></template>
        </el-table-column>
      </el-table>
    </div>
  </section>

  <!-- 新增/编辑驿站物资弹窗 -->
  <el-dialog v-model="itemDialogVisible" :title="itemForm.id ? '编辑驿站物资与补货' : '新增爱心驿站物资'" width="480px">
    <el-form :model="itemForm" label-width="100px">
      <el-form-item label="物资编码" required><el-input v-model="itemForm.itemCode" placeholder="如 MALL-09" /></el-form-item>
      <el-form-item label="物资名称" required><el-input v-model="itemForm.itemName" /></el-form-item>
      <el-form-item label="分类" required>
        <el-select v-model="itemForm.category" style="width: 100%">
          <el-option label="米面粮油" value="米面粮油" />
          <el-option label="健康器材" value="健康器材" />
          <el-option label="便民服务券" value="便民服务券" />
        </el-select>
      </el-form-item>
      <el-form-item label="所需时间币" required><el-input-number v-model="itemForm.requiredCoins" :min="1" :precision="2" /></el-form-item>
      <el-form-item label="当前库存" required><el-input-number v-model="itemForm.stock" :min="0" /></el-form-item>
      <el-form-item label="领取说明"><el-input v-model="itemForm.description" type="textarea" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="itemDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="saveItem">保存物资</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { timebankApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { assetTypeLabel, bizTypeLabel, directionLabel, exchangeStatusLabel, formatDateTime } from '@/utils/formatters'

const auth = useAuthStore()
const activeTab = ref('verify')
const verifyCode = ref('')
const exchanges = ref<any[]>([])
const items = ref<any[]>([])
const ledgers = ref<any[]>([])
const subsidyForm = reactive({ elderId: 2, amount: 30, remark: '高龄独居困难补贴追加' })

const itemDialogVisible = ref(false)
const itemForm = reactive<any>({ id: null, itemCode: '', itemName: '', category: '米面粮油', requiredCoins: 20, stock: 20, status: 1, description: '' })

async function loadAll() {
  const [exRes, itRes, ldRes]: any = await Promise.all([
    timebankApi.allExchanges({ pageNum: 1, pageSize: 30 }),
    timebankApi.listMallItems(true),
    timebankApi.listLedgers({ allAccounts: true, pageNum: 1, pageSize: 30 })
  ])
  exchanges.value = exRes.data?.records || []
  items.value = itRes.data || []
  ledgers.value = ldRes.data?.records || []
}

async function doVerify() {
  if (!verifyCode.value.trim()) return ElMessage.warning('请输入 8 位核销码')
  await timebankApi.verifyExchange(verifyCode.value.trim())
  ElMessage.success('核销发放成功')
  verifyCode.value = ''
  loadAll()
}

async function grantSubsidy() {
  await timebankApi.grantSubsidy(subsidyForm)
  ElMessage.success('已发放定向困难公益补贴并写入不可篡改流水')
  loadAll()
}

function openItemDialog(row?: any) {
  if (row) {
    Object.assign(itemForm, { ...row, requiredCoins: Number(row.requiredCoins) })
  } else {
    Object.assign(itemForm, { id: null, itemCode: 'MALL-09', itemName: '', category: '米面粮油', requiredCoins: 20, stock: 20, status: 1, description: '' })
  }
  itemDialogVisible.value = true
}

async function saveItem() {
  if (!itemForm.itemCode || !itemForm.itemName) return ElMessage.warning('请填写物资编码与名称')
  await timebankApi.saveMallItem(itemForm)
  ElMessage.success('驿站物资保存成功')
  itemDialogVisible.value = false
  loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.sub-bar {
  padding: 14px 24px;
  border-bottom: 1px solid var(--line);
  background: #fafbfc;
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}
.field-lbl {
  font-size: var(--text-sm);
  color: var(--ink-secondary);
  font-weight: 600;
}
.verify-code {
  color: var(--accent);
  letter-spacing: 0.06em;
}
</style>
