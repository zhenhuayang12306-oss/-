<template>
  <div ref="pageRef" class="sys-page">
    <section class="workspace-sheet reveal-card">
      <div class="workspace-head">
        <div>
          <h1 class="workspace-title">算法权重与权限审计中心</h1>
          <p class="workspace-desc">
            实时调节离线 Haversine 四维派单权重并预览决策雷达形变，集中审阅不可删改敏感查阅日志与多角色 RBAC
          </p>
        </div>
        <div class="segmented-control" role="tablist" aria-label="系统配置切换" data-tour="sys-tabs">
          <button type="button" :class="{ active: activeTab === 'weights' }" @click="activeTab = 'weights'">推荐算法调参</button>
          <button type="button" :class="{ active: activeTab === 'audit' }" @click="activeTab = 'audit'">敏感查阅审计</button>
          <button type="button" :class="{ active: activeTab === 'users' }" @click="activeTab = 'users'">多角色 RBAC</button>
        </div>
      </div>

      <!-- Tab 1: 7:5 Split Sliders + Live SVG 4-Axis Radar -->
      <div v-if="activeTab === 'weights'" class="weights-split">
        <div class="weights-controls">
          <div class="preset-block" data-tour="sys-presets">
            <span class="preset-title"><PhSlidersHorizontal :size="15" weight="duotone" />一键场景策略预设</span>
            <div class="preset-row">
              <button
                v-for="p in presets"
                :key="p.key"
                type="button"
                class="preset-btn"
                :class="{ active: isPresetActive(p) }"
                @click="applyPreset(p, $event)"
              >
                <strong>{{ p.name }}</strong>
                <span class="num-tabular">{{ p.hint }}</span>
              </button>
            </div>
          </div>

          <div class="slider-list">
            <div class="slider-card">
              <div class="sl-head">
                <span class="sl-dot is-blue"></span>
                <strong>地理距离权重 w1（Haversine 球面距离）</strong>
                <span class="sl-pct num-tabular">{{ Math.round(weights.distance * 100) }}%</span>
              </div>
              <el-slider v-model="weights.distance" :min="0" :max="1" :step="0.05" show-input />
            </div>

            <div class="slider-card">
              <div class="sl-head">
                <span class="sl-dot is-emerald"></span>
                <strong>专业技能匹配权重 w2（失能陪护 / 急救认证）</strong>
                <span class="sl-pct num-tabular">{{ Math.round(weights.skill * 100) }}%</span>
              </div>
              <el-slider v-model="weights.skill" :min="0" :max="1" :step="0.05" show-input />
            </div>

            <div class="slider-card">
              <div class="sl-head">
                <span class="sl-dot is-amber"></span>
                <strong>历史综合评分权重 w3（老人履约五星口碑）</strong>
                <span class="sl-pct num-tabular">{{ Math.round(weights.rating * 100) }}%</span>
              </div>
              <el-slider v-model="weights.rating" :min="0" :max="1" :step="0.05" show-input />
            </div>

            <div class="slider-card">
              <div class="sl-head">
                <span class="sl-dot is-indigo"></span>
                <strong>当前空闲负载权重 w4（在途工单均衡防过载）</strong>
                <span class="sl-pct num-tabular">{{ Math.round(weights.load * 100) }}%</span>
              </div>
              <el-slider v-model="weights.load" :min="0" :max="1" :step="0.05" show-input />
            </div>
          </div>

          <div class="save-bar" data-tour="sys-save">
            <div class="sum-indicator num-tabular" :class="sumValid ? 'is-ok' : 'is-err'">
              <PhCheckCircle v-if="sumValid" :size="18" weight="fill" />
              <PhWarningCircle v-else :size="18" weight="fill" />
              <span>当前合计：<strong>{{ weightSum.toFixed(2) }}</strong></span>
              <small>{{ sumValid ? '符合归一化要求，保存即刷新 Redis' : '四项之和必须严格等于 1.00' }}</small>
            </div>
            <el-button type="primary" size="large" :disabled="!sumValid" @click="saveWeights">
              保存并实时生效
            </el-button>
          </div>
        </div>

        <!-- Live Reactive SVG 4-Axis Radar -->
        <aside class="radar-panel" data-tour="sys-radar">
          <div class="radar-head">
            <span class="radar-badge"><PhSparkle :size="14" weight="duotone" />实时调度策略雷达</span>
            <p>拖动滑块或点击预设，下方四维权重重心实时形变预览</p>
          </div>

          <div class="radar-svg-wrap">
            <svg viewBox="0 0 300 300" class="radar-svg" aria-label="四维派单权重雷达图">
              <!-- Concentric rings -->
              <polygon
                v-for="r in [22, 44, 66, 88, 106]"
                :key="r"
                :points="`150,${150 - r} ${150 + r},150 150,${150 + r} ${150 - r},150`"
                fill="none"
                stroke="#e2e8f0"
                stroke-width="1"
              />
              <!-- Axes -->
              <line x1="150" y1="44" x2="150" y2="256" stroke="#cbd5e1" stroke-dasharray="3 3" />
              <line x1="44" y1="150" x2="256" y2="150" stroke="#cbd5e1" stroke-dasharray="3 3" />

              <!-- Dynamic Weight Polygon -->
              <polygon
                :points="radarPoints"
                fill="rgba(30, 64, 175, 0.20)"
                stroke="#1e40af"
                stroke-width="2.5"
                stroke-linejoin="round"
                class="radar-poly"
              />

              <!-- Vertices -->
              <circle :cx="150" :cy="radarCoords.topY" r="5.5" fill="#1e40af" stroke="#fff" stroke-width="2" class="radar-pt" />
              <circle :cx="radarCoords.rightX" :cy="150" r="5.5" fill="#059669" stroke="#fff" stroke-width="2" class="radar-pt" />
              <circle :cx="150" :cy="radarCoords.bottomY" r="5.5" fill="#d97706" stroke="#fff" stroke-width="2" class="radar-pt" />
              <circle :cx="radarCoords.leftX" :cy="150" r="5.5" fill="#6366f1" stroke="#fff" stroke-width="2" class="radar-pt" />

              <!-- Axis Labels -->
              <text x="150" y="22" text-anchor="middle" class="ax-lbl">距离 w1</text>
              <text x="150" y="36" text-anchor="middle" class="ax-val is-blue">{{ weights.distance.toFixed(2) }}</text>

              <text x="275" y="146" text-anchor="middle" class="ax-lbl">技能 w2</text>
              <text x="275" y="161" text-anchor="middle" class="ax-val is-emerald">{{ weights.skill.toFixed(2) }}</text>

              <text x="150" y="275" text-anchor="middle" class="ax-lbl">评分 w3</text>
              <text x="150" y="290" text-anchor="middle" class="ax-val is-amber">{{ weights.rating.toFixed(2) }}</text>

              <text x="25" y="146" text-anchor="middle" class="ax-lbl">负载 w4</text>
              <text x="25" y="161" text-anchor="middle" class="ax-val is-indigo">{{ weights.load.toFixed(2) }}</text>
            </svg>
          </div>

          <div class="radar-insight">
            <strong>当前策略倾向：{{ strategySummary }}</strong>
            <span>公式：Total = 100 × (w1·距离 + w2·技能 + w3·评分 + w4·负载)</span>
          </div>
        </aside>
      </div>

      <!-- Tab 2: Sensitive Unmask Audit Logs -->
      <div v-else-if="activeTab === 'audit'">
        <div class="audit-strip">
          <PhEye :size="17" weight="duotone" />
          <span>以下记录由系统在管理员申请放行敏感明文时自动强制落库，禁止任何角色篡改或删除。</span>
        </div>
        <el-table :data="auditLogs" class="modern-table" style="width: 100%">
          <el-table-column prop="id" label="流水号" width="80">
            <template #default="{ row }"><span class="num-tabular">#{{ row.id }}</span></template>
          </el-table-column>
          <el-table-column prop="operatorName" label="查阅管理员" width="155" show-overflow-tooltip />
          <el-table-column label="目标老人档案" width="120">
            <template #default="{ row }"><span class="num-tabular">档案 #{{ row.targetElderId }}</span></template>
          </el-table-column>
          <el-table-column label="放行敏感字段" min-width="210">
            <template #default="{ row }">
              <div class="pill-wrap">
                <span v-for="(f, idx) in parseAuditFields(row.targetFields)" :key="idx" class="field-pill">{{ f }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="业务查阅事由" min-width="175" show-overflow-tooltip />
          <el-table-column prop="clientIp" label="来源 IP" width="125" />
          <el-table-column label="查阅时间" width="155">
            <template #default="{ row }"><span class="num-tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
        </el-table>
      </div>

      <!-- Tab 3: Multi-Role RBAC Management -->
      <div v-else>
        <div class="sub-bar">
          <el-input
            v-model="userQuery.keyword"
            placeholder="搜索账号或姓名"
            clearable
            style="width: 230px"
            @keyup.enter="loadUsers"
          />
          <el-button type="primary" @click="loadUsers">搜索账号</el-button>
          <span class="rbac-hint">支持同一自然人兼任「子女 + 志愿者」等复合角色授权</span>
        </div>
        <el-table :data="users" class="modern-table" style="width: 100%">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="登录账号" width="135" />
          <el-table-column prop="realName" label="姓名" width="155" show-overflow-tooltip />
          <el-table-column prop="phone" label="脱敏手机号" width="135" />
          <el-table-column label="已授予复合角色" min-width="255">
            <template #default="{ row }">
              <div class="pill-wrap">
                <span v-for="r in row.roles || []" :key="r" class="role-pill" :class="roleTone(r)">
                  {{ roleLabel(r) }}
                </span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="125" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openRoleEdit(row)">
                <PhUserGear :size="15" style="margin-right: 4px" />调整角色
              </el-button>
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
      <el-checkbox-group v-model="editingRoles" class="role-check-grid">
        <el-checkbox value="ROLE_ADMIN">居委会管理员</el-checkbox>
        <el-checkbox value="ROLE_GRID_WORKER">社区网格员</el-checkbox>
        <el-checkbox value="ROLE_VOLUNTEER">志愿者</el-checkbox>
        <el-checkbox value="ROLE_FAMILY">子女 / 家属</el-checkbox>
        <el-checkbox value="ROLE_ELDER">老人</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveUserRoles">保存授权</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  PhCheckCircle,
  PhEye,
  PhSlidersHorizontal,
  PhSparkle,
  PhUserGear,
  PhWarningCircle
} from '@phosphor-icons/vue'
import { authApi, systemApi } from '@/api'
import { formatDateTime, parseAuditFields, roleLabel } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const { staggerReveal, springTap } = useMotionPreference()
const pageRef = ref<HTMLElement | null>(null)

const activeTab = ref('weights')
const weights = reactive({ distance: 0.35, skill: 0.30, rating: 0.20, load: 0.15 })
const weightSum = computed(() => weights.distance + weights.skill + weights.rating + weights.load)
const sumValid = computed(() => Math.abs(weightSum.value - 1) < 0.001)

const presets = [
  { key: 'balanced', name: '均衡推荐', hint: '0.35 / 0.30 / 0.20 / 0.15', values: { distance: 0.35, skill: 0.30, rating: 0.20, load: 0.15 } },
  { key: 'urgent', name: '紧急就近优先', hint: '0.55 / 0.15 / 0.15 / 0.15', values: { distance: 0.55, skill: 0.15, rating: 0.15, load: 0.15 } },
  { key: 'care', name: '失能护理优先', hint: '0.20 / 0.50 / 0.20 / 0.10', values: { distance: 0.20, skill: 0.50, rating: 0.20, load: 0.10 } }
]

function isPresetActive(p: (typeof presets)[number]) {
  return (
    Math.abs(weights.distance - p.values.distance) < 0.01 &&
    Math.abs(weights.skill - p.values.skill) < 0.01 &&
    Math.abs(weights.rating - p.values.rating) < 0.01 &&
    Math.abs(weights.load - p.values.load) < 0.01
  )
}

function applyPreset(p: (typeof presets)[number], ev: MouseEvent) {
  springTap(ev.currentTarget as HTMLElement)
  weights.distance = p.values.distance
  weights.skill = p.values.skill
  weights.rating = p.values.rating
  weights.load = p.values.load
}

// Normalize visual radar radius: weight 0..0.75 maps smoothly up to max radius 106px
const radarCoords = computed(() => {
  const maxR = 106
  const scale = (w: number) => Math.max(14, Math.min(maxR, (w / 0.7) * maxR))
  return {
    topY: Number((150 - scale(weights.distance)).toFixed(1)),
    rightX: Number((150 + scale(weights.skill)).toFixed(1)),
    bottomY: Number((150 + scale(weights.rating)).toFixed(1)),
    leftX: Number((150 - scale(weights.load)).toFixed(1))
  }
})

const radarPoints = computed(() => {
  const c = radarCoords.value
  return `150,${c.topY} ${c.rightX},150 150,${c.bottomY} ${c.leftX},150`
})

const strategySummary = computed(() => {
  const maxW = Math.max(weights.distance, weights.skill, weights.rating, weights.load)
  if (weights.distance === maxW && weights.distance >= 0.45) return '极速就近响应（优先 15 分钟生活圈志愿者）'
  if (weights.skill === maxW && weights.skill >= 0.4) return '专业护理导向（优先具备失能/助医技能认证）'
  if (weights.rating === maxW && weights.rating >= 0.35) return '高口碑优先（优先五星历史履约志愿者）'
  if (weights.load === maxW && weights.load >= 0.35) return '负载均衡优先（防止单一志愿者过度接单）'
  return '多维均衡调度（兼顾距离、技能与口碑）'
})

const auditLogs = ref<any[]>([])
const users = ref<any[]>([])
const userTotal = ref(0)
const userQuery = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const roleDialogVisible = ref(false)
const editingUserId = ref<number>(0)
const editingRoles = ref<string[]>([])

function roleTone(r: string) {
  if (r === 'ROLE_ADMIN') return 'is-blue'
  if (r === 'ROLE_GRID_WORKER') return 'is-emerald'
  if (r === 'ROLE_VOLUNTEER') return 'is-amber'
  if (r === 'ROLE_FAMILY') return 'is-indigo'
  return 'is-teal'
}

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
  ElMessage.success('推荐算法权重已保存并实时刷新 Redis 缓存')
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

onMounted(async () => {
  await loadAll()
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-card')
})
</script>

<style scoped>
.sys-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.weights-split {
  padding: 24px;
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(300px, 5fr);
  gap: 24px;
  align-items: start;
}

.weights-controls {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.preset-block {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preset-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink-secondary);
}

.preset-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.preset-btn {
  appearance: none;
  font-family: inherit;
  text-align: left;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--line);
  background: #f8fafc;
  cursor: pointer;
  transition: border-color 160ms var(--ease-out), background-color 160ms var(--ease-out);
}

.preset-btn strong {
  display: block;
  font-size: 13.5px;
  color: var(--ink-primary);
}

.preset-btn span {
  display: block;
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--ink-muted);
}

.preset-btn.active {
  border-color: #1e40af;
  background: #eff6ff;
}

.preset-btn.active strong {
  color: #1e40af;
}

.slider-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.slider-card {
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 12px 16px 8px;
}

.sl-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 13.5px;
  color: var(--ink-primary);
}

.sl-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.sl-dot.is-blue {
  background: #1e40af;
}
.sl-dot.is-emerald {
  background: #059669;
}
.sl-dot.is-amber {
  background: #d97706;
}
.sl-dot.is-indigo {
  background: #6366f1;
}

.sl-pct {
  margin-left: auto;
  font-weight: 800;
  color: #1e40af;
}

.save-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid var(--line);
}

.sum-indicator {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}

.sum-indicator.is-ok {
  color: #059669;
}
.sum-indicator.is-err {
  color: #dc2626;
}

.sum-indicator small {
  color: var(--ink-muted);
  font-size: 12.5px;
}

/* Radar Panel */
.radar-panel {
  background: linear-gradient(180deg, #f8fbff 0%, #ffffff 100%);
  border: 1px solid #dbeafe;
  border-radius: 14px;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

.radar-head {
  width: 100%;
  text-align: center;
}

.radar-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
  font-size: 12px;
  font-weight: 700;
}

.radar-head p {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.radar-svg-wrap {
  width: 100%;
  max-width: 295px;
}

.radar-svg {
  width: 100%;
  height: auto;
  display: block;
}

.radar-poly,
.radar-pt {
  transition: all 260ms cubic-bezier(0.22, 1, 0.36, 1);
}

.ax-lbl {
  font-size: 11px;
  font-weight: 600;
  fill: #475569;
}

.ax-val {
  font-size: 11.5px;
  font-weight: 800;
  font-family: 'IBM Plex Mono', monospace;
}

.ax-val.is-blue {
  fill: #1e40af;
}
.ax-val.is-emerald {
  fill: #059669;
}
.ax-val.is-amber {
  fill: #d97706;
}
.ax-val.is-indigo {
  fill: #6366f1;
}

.radar-insight {
  width: 100%;
  padding: 11px 14px;
  border-radius: 10px;
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  text-align: center;
}

.radar-insight strong {
  display: block;
  font-size: 13px;
  color: #1e3a8a;
}

.radar-insight span {
  display: block;
  margin-top: 3px;
  font-size: 11.5px;
  color: #3b82f6;
  font-family: 'IBM Plex Mono', monospace;
}

/* Audit & RBAC */
.audit-strip {
  padding: 12px 24px;
  background: #fffbeb;
  border-bottom: 1px solid #fde68a;
  color: #92400e;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 500;
}

.sub-bar {
  padding: 14px 24px;
  border-bottom: 1px solid var(--line);
  background: #fafbfc;
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}

.rbac-hint {
  margin-left: auto;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.pill-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.field-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: #fef2f2;
  color: #b91c1c;
}

.role-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
}

.role-pill.is-blue {
  background: #eff6ff;
  color: #1e40af;
}
.role-pill.is-emerald {
  background: #ecfdf5;
  color: #047857;
}
.role-pill.is-amber {
  background: #fffbeb;
  color: #b45309;
}
.role-pill.is-indigo {
  background: #eef2ff;
  color: #4338ca;
}
.role-pill.is-teal {
  background: #f0fdfa;
  color: #0f766e;
}

.role-check-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

@media (max-width: 1060px) {
  .weights-split {
    grid-template-columns: 1fr;
  }
  .preset-row {
    grid-template-columns: 1fr;
  }
}
</style>
