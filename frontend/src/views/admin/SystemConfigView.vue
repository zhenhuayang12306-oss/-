<template>
  <section class="workspace-sheet">
    <div class="workspace-head">
      <div>
        <h1 class="workspace-title">算法权重与权限审计</h1>
        <p class="workspace-desc">实时调节四维推荐派单权重、查阅不可删改的敏感数据访问审计日志与多角色授权</p>
      </div>
      <div class="segmented-control" role="tablist" aria-label="系统配置切换">
        <button type="button" :class="{ active: activeTab === 'weights' }" @click="activeTab = 'weights'">推荐算法调参</button>
        <button type="button" :class="{ active: activeTab === 'audit' }" @click="activeTab = 'audit'">敏感查阅审计</button>
        <button type="button" :class="{ active: activeTab === 'users' }" @click="activeTab = 'users'">多角色 RBAC</button>
      </div>
    </div>

    <!-- Tab 1: 权重动态调参 -->
    <div v-if="activeTab === 'weights'" class="config-body">
      <p class="config-lead">
        修改后实时刷新 Redis 配置缓存并在下一次智能推荐派单中生效，四项权重之和须严格等于 1.00。
      </p>
      <el-form label-width="210px" style="max-width: 640px">
        <el-form-item label="地理距离权重 w1 (Haversine)">
          <el-slider v-model="weights.distance" :min="0" :max="1" :step="0.05" show-input />
        </el-form-item>
        <el-form-item label="专业技能匹配权重 w2">
          <el-slider v-model="weights.skill" :min="0" :max="1" :step="0.05" show-input />
        </el-form-item>
        <el-form-item label="历史综合评分权重 w3">
          <el-slider v-model="weights.rating" :min="0" :max="1" :step="0.05" show-input />
        </el-form-item>
        <el-form-item label="当前空闲负载权重 w4">
          <el-slider v-model="weights.load" :min="0" :max="1" :step="0.05" show-input />
        </el-form-item>
        <el-form-item label="当前权重合计">
          <span
            class="weight-sum num-tabular"
            :class="Math.abs(weightSum - 1) < 0.001 ? 'is-ok' : 'is-err'"
          >
            {{ weightSum.toFixed(2) }}（{{ Math.abs(weightSum - 1) < 0.001 ? '符合归一化要求' : '必须等于 1.00' }}）
          </span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :disabled="Math.abs(weightSum - 1) >= 0.001" @click="saveWeights">
            保存并实时生效
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- Tab 2: 敏感数据查阅审计日志 -->
    <div v-else-if="activeTab === 'audit'">
      <el-table :data="auditLogs" class="modern-table" style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="operatorName" label="查阅管理员" width="150" show-overflow-tooltip />
        <el-table-column prop="targetElderId" label="老人档案 ID" width="105" />
        <el-table-column label="查阅敏感字段" min-width="185">
          <template #default="{ row }">
            <span>{{ parseAuditFields(row.targetFields).join(' · ') }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="业务查阅事由" min-width="165" show-overflow-tooltip />
        <el-table-column prop="clientIp" label="来源 IP" width="120" />
        <el-table-column label="查阅时间" width="150">
          <template #default="{ row }"><span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span></template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Tab 3: 多角色 RBAC 账号管理 -->
    <div v-else>
      <div class="sub-bar">
        <el-input v-model="userQuery.keyword" placeholder="搜索账号或姓名" clearable style="width: 220px" @keyup.enter="loadUsers" />
        <el-button type="primary" @click="loadUsers">搜索</el-button>
      </div>
      <el-table :data="users" class="modern-table" style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="账号" width="135" />
        <el-table-column prop="realName" label="姓名" width="150" show-overflow-tooltip />
        <el-table-column prop="phone" label="脱敏手机号" width="135" />
        <el-table-column label="复合角色" min-width="230">
          <template #default="{ row }">
            <span>{{ (row.roles || []).map((r: string) => roleLabel(r)).join(' · ') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="openRoleEdit(row)">调整角色</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="sheet-footer">
        <el-pagination
          v-model:current-page="userQuery.pageNum"
          v-model:page-size="userQuery.pageSize"
          :total="userTotal"
          layout="total, prev, pager, next"
          @current-change="loadUsers"
        />
      </div>
    </div>
  </section>

  <el-dialog v-model="roleDialogVisible" title="配置用户复合角色授权" width="460px">
    <el-checkbox-group v-model="editingRoles">
      <el-checkbox value="ROLE_ADMIN">居委会管理员</el-checkbox>
      <el-checkbox value="ROLE_GRID_WORKER">社区网格员</el-checkbox>
      <el-checkbox value="ROLE_VOLUNTEER">志愿者</el-checkbox>
      <el-checkbox value="ROLE_FAMILY">子女/家属</el-checkbox>
      <el-checkbox value="ROLE_ELDER">老人</el-checkbox>
    </el-checkbox-group>
    <template #footer>
      <el-button @click="roleDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="saveUserRoles">保存授权</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi, systemApi } from '@/api'
import { formatDateTime, parseAuditFields, roleLabel } from '@/utils/formatters'

const activeTab = ref('weights')
const weights = reactive({ distance: 0.35, skill: 0.30, rating: 0.20, load: 0.15 })
const weightSum = computed(() => weights.distance + weights.skill + weights.rating + weights.load)

const auditLogs = ref<any[]>([])
const users = ref<any[]>([])
const userTotal = ref(0)
const userQuery = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const roleDialogVisible = ref(false)
const editingUserId = ref<number>(0)
const editingRoles = ref<string[]>([])

async function loadUsers() {
  const uRes: any = await authApi.listUsers(userQuery)
  users.value = uRes.data?.records || []
  userTotal.value = uRes.data?.total || 0
}

async function loadAll() {
  const [cfgRes, auRes]: any = await Promise.all([
    systemApi.listConfigs('DISPATCH_WEIGHT'),
    systemApi.listAuditLogs({ pageNum: 1, pageSize: 30 })
  ])
  for (const c of cfgRes.data || []) {
    if (c.configKey === 'dispatch.weight.distance') weights.distance = Number(c.configValue)
    if (c.configKey === 'dispatch.weight.skill') weights.skill = Number(c.configValue)
    if (c.configKey === 'dispatch.weight.rating') weights.rating = Number(c.configValue)
    if (c.configKey === 'dispatch.weight.load') weights.load = Number(c.configValue)
  }
  auditLogs.value = auRes.data?.records || []
  await loadUsers()
}

async function saveWeights() {
  await systemApi.updateDispatchWeights(weights)
  ElMessage.success('推荐算法权重已保存并实时生效')
}

function openRoleEdit(row: any) {
  editingUserId.value = row.id
  editingRoles.value = [...(row.roles || [])]
  roleDialogVisible.value = true
}

async function saveUserRoles() {
  await authApi.updateUserRoles(editingUserId.value, editingRoles.value)
  ElMessage.success('用户复合角色授权已更新')
  roleDialogVisible.value = false
  loadUsers()
}

onMounted(loadAll)
</script>

<style scoped>
.config-body {
  padding: 24px 28px 32px;
}
.config-lead {
  margin: 0 0 22px;
  font-size: var(--text-body);
  color: var(--ink-secondary);
  max-width: 60ch;
}
.weight-sum {
  font-weight: 700;
  font-size: 15px;
}
.weight-sum.is-ok {
  color: var(--status-ok);
}
.weight-sum.is-err {
  color: var(--status-danger);
}
.sub-bar {
  padding: 14px 24px;
  border-bottom: 1px solid var(--line);
  background: #fafbfc;
  display: flex;
  gap: 10px;
  align-items: center;
}
</style>
