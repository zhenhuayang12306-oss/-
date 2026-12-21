<template>
  <el-container class="admin-shell">
    <el-aside width="248px" class="admin-aside" data-tour="admin-sidebar">
      <div class="brand" @click="goDefaultHome">
        <div class="brand-left">
          <span class="brand-seal" aria-hidden="true">邻</span>
          <span class="brand-wordmark">时邻</span>
        </div>
        <span class="brand-role-note">{{ auth.isAdmin ? '居委会统筹台' : '网格一线台' }}</span>
      </div>

      <!-- 居委会管理员专属统筹菜单（6 项） -->
      <el-menu v-if="auth.isAdmin" :default-active="$route.path" router class="modern-menu">
        <el-menu-item index="/admin/dashboard">
          <PhChartLineUp :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>全社区态势大屏</span>
        </el-menu-item>
        <el-menu-item index="/admin/elders">
          <PhUsersThree :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>全社区老人档案</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <PhClipboardText :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>跨网格工单调度</span>
        </el-menu-item>
        <el-menu-item index="/admin/reviews">
          <PhShieldWarning :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>异常工单终审</span>
        </el-menu-item>
        <el-menu-item index="/admin/timebank">
          <PhCoins :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>时间银行与驿站</span>
        </el-menu-item>
        <el-menu-item index="/admin/system">
          <PhSlidersHorizontal :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>权限与算法配置</span>
        </el-menu-item>
      </el-menu>

      <!-- 社区网格员专属一线菜单（5 项，彻底隔离全局大屏与系统配置） -->
      <el-menu v-else :default-active="$route.path" router class="modern-menu">
        <el-menu-item index="/admin/grid-workbench">
          <PhMapTrifold :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>本网格一线工作台</span>
        </el-menu-item>
        <el-menu-item index="/admin/elders">
          <PhUsersThree :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>本网格老人与代建档</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <PhClipboardText :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>本网格工单与代下单</span>
        </el-menu-item>
        <el-menu-item index="/admin/reviews">
          <PhShieldCheck :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>异常现场核实上报</span>
        </el-menu-item>
        <el-menu-item index="/admin/timebank">
          <PhQrCode :size="18" weight="duotone" class="menu-ico" aria-hidden="true" />
          <span>爱心驿站扫码核销</span>
        </el-menu-item>
      </el-menu>

      <div class="aside-footer">
        <div class="aside-account">
          <span class="acct-avatar" aria-hidden="true">{{ shortName.slice(0, 1) }}</span>
          <div class="acct-meta">
            <strong>{{ shortName }}</strong>
            <span>{{ auth.isAdmin ? '居委会管理员 · 全社区' : `网格员 · 第 ${auth.user?.gridId || 1} 网格` }}</span>
          </div>
        </div>
        <div class="aside-links">
          <button type="button" class="text-action" @click="$router.push('/portal')">门户首页</button>
          <button type="button" class="text-action" @click="$router.push('/m/home')">移动关怀端</button>
        </div>
      </div>
    </el-aside>

    <el-container class="admin-body">
      <el-header class="admin-header" data-tour="admin-header">
        <div class="header-context">
          <span class="context-title">{{ currentPageTitle }}</span>
          <span class="role-scope-chip">
            {{ auth.isAdmin ? '统筹终审视角' : '本网格包片执行视角' }}
          </span>
        </div>
        <div class="header-actions">
          <button
            type="button"
            class="header-btn"
            :aria-pressed="motionEnabled"
            @click="toggleMotion"
          >
            <PhPause v-if="motionEnabled" :size="14" weight="bold" aria-hidden="true" />
            <PhPlay v-else :size="14" weight="bold" aria-hidden="true" />
            <span>{{ motionEnabled ? '动效开' : '动效关' }}</span>
          </button>
          <button type="button" class="header-btn" @click="replayCurrentTour">
            <PhSparkle :size="14" weight="duotone" aria-hidden="true" />
            <span>新手引导</span>
          </button>
          <button type="button" class="header-btn" @click="guideOpen = true">
            <PhBookOpenText :size="14" weight="duotone" aria-hidden="true" />
            <span>使用手册</span>
          </button>
          <button v-if="auth.isAdmin" type="button" class="header-btn is-accent" @click="$router.push('/admin/dashboard')">
            <PhChartLineUp :size="14" weight="bold" aria-hidden="true" />
            <span>打开态势大屏</span>
          </button>
          <button v-else type="button" class="header-btn is-accent" @click="$router.push('/admin/grid-workbench')">
            <PhMapTrifold :size="14" weight="bold" aria-hidden="true" />
            <span>本网格工作台</span>
          </button>
          <button type="button" class="header-btn is-danger" @click="handleLogout">
            <PhSignOut :size="14" weight="bold" aria-hidden="true" />
            <span>退出</span>
          </button>
        </div>
      </el-header>

      <el-main class="admin-main" data-tour="admin-main">
        <router-view v-slot="{ Component, route: r }">
          <Transition name="page-fade" mode="out-in">
            <component :is="Component" :key="r.path" />
          </Transition>
        </router-view>
      </el-main>
    </el-container>

    <GuideDrawer v-model="guideOpen" @replay-tour="replayCurrentTour" />
    <ProductTour
      ref="tourRef"
      :key="tourKey"
      :tour-key="tourKey"
      :tour-label="currentTourLabel"
      :steps="currentTourSteps"
      :auto-start="isTourAutoRoute"
    />
  </el-container>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  PhBookOpenText,
  PhChartLineUp,
  PhClipboardText,
  PhCoins,
  PhMapTrifold,
  PhPause,
  PhPlay,
  PhQrCode,
  PhShieldCheck,
  PhShieldWarning,
  PhSignOut,
  PhSlidersHorizontal,
  PhSparkle,
  PhUsersThree
} from '@phosphor-icons/vue'
import { useAuthStore } from '@/stores/auth'
import { useMotionPreference } from '@/composables/usePageMotion'
import GuideDrawer from '@/components/GuideDrawer.vue'
import ProductTour, { type TourStepConfig } from '@/components/ProductTour.vue'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const { motionEnabled, toggleMotion } = useMotionPreference()

const guideOpen = ref(false)
const tourRef = ref<InstanceType<typeof ProductTour> | null>(null)

const shortName = computed(() => String(auth.user?.realName || '工作人员').replace(/\(.*?\)/g, ''))

const titleMap = computed<Record<string, string>>(() => ({
  '/admin/grid-workbench': '本网格一线包片工作台',
  '/admin/elders': auth.isAdmin ? '全社区老人健康档案与审计' : '本网格老人档案与代建档',
  '/admin/orders': auth.isAdmin ? '跨网格助老工单智能调度' : '本网格代客下单与协调',
  '/admin/reviews': auth.isAdmin ? '异常工单终审裁决' : '本网格异常工单现场核实',
  '/admin/timebank': auth.isAdmin ? '时间银行补贴与驿站管理' : '爱心驿站线下扫码核销',
  '/admin/system': '算法权重与权限审计'
}))

const currentPageTitle = computed(() => titleMap.value[route.path] || '社区治理工作台')

const tourKey = computed(() => {
  const seg = route.path.replace(/^\/admin\//, '').replace(/\W+/g, '_') || 'console'
  return `${auth.isAdmin ? 'admin' : 'grid'}_${seg}_v2`
})

const currentTourLabel = computed(() => {
  const map: Record<string, string> = {
    '/admin/grid-workbench': '网格工作台指引',
    '/admin/elders': '老人档案库指引',
    '/admin/orders': '工单调度台指引',
    '/admin/reviews': '异常复核台指引',
    '/admin/timebank': '时间银行指引',
    '/admin/system': '算法与审计指引'
  }
  return map[route.path] || '工作台指引'
})

const isTourAutoRoute = computed(() => route.path === '/admin/grid-workbench')

const currentTourSteps = computed<TourStepConfig[]>(() => {
  if (route.path === '/admin/grid-workbench') {
    return [
      {
        selector: '[data-tour="grid-banner"]',
        title: '您的责任网格专属工作台',
        description: '系统已严格锁定您归属的社区网格。与居委会管理员不同，您专注本网格一线服务，无需跨网查看全局数据。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="grid-actions"]',
        title: '三大高频一线快捷入口',
        description: '可一键为无手机高龄老人上门代建档案、代客下单，或进入社区爱心驿站扫码核销米面粮油。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="grid-verify"]',
        title: '异常工单现场核实（双岗制衡）',
        description: '触发围栏或时长风控的异常单，由您上门/电话核实并提交说明，上报居委会管理员作最终资金裁定。',
        placement: 'top'
      },
      {
        selector: '[data-tour="grid-orders"]',
        title: '本网格公海急单就近协调',
        description: '实时盯着本网格待接工单，有超时急单可随时进入调度台协调就近志愿者接单。',
        placement: 'top'
      }
    ]
  }

  if (route.path === '/admin/elders') {
    return [
      {
        selector: '[data-tour="elders-kpi"]',
        title: '老龄建档态势与隐私脱敏护盾',
        description: '实时展示在册老人、独居失能重点对象及无手机纯档案数；当前角色的数据脱敏与隔离规则自动生效。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="elders-filter"]',
        title: '人群快捷筛选与一键建档',
        description: '点击失能/独居/无手机筛选胶囊可秒级定位目标长辈，支持从态势大屏带参直达；点右侧「新增建档」即可开通独立时间账本。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="elders-head"]',
        title: '强审计查看明文与账号认领',
        description: auth.isAdmin
          ? '列表中身份证与手机号默认星号脱敏；管理员点击行内「查看明文」并填写事由后，系统强制落库不可篡改审计日志并放行明文。'
          : '您对本网格老人可见完整联系方式，跨网格自动脱敏；对无手机纯档案可随时协助老人绑定手机号认领登录。',
        placement: 'bottom'
      }
    ]
  }

  if (route.path === '/admin/orders') {
    return [
      {
        selector: '[data-tour="orders-kpi"]',
        title: '4 态可点击状态卡秒筛工单',
        description: '点击任意状态卡片即可瞬间切换「全部 / 公海待接 / 风控待核 / 已完结」工单列表，实时同步最新数量。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="orders-toolbar"]',
        title: 'PC 端代无手机老人下单',
        description: '接到高龄无手机老人电话或上门求助时，直接点击「代无手机老人下单」，自动优先扣减当月社区公益补贴。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="orders-head"]',
        title: '离线四维可解释智能推荐派单',
        description: '对待接工单点击「智能推荐」，系统按 Haversine 球面距离、技能、评分、负载四维打分排序，展示每位志愿者得分明细并支持一键指派。',
        placement: 'bottom'
      }
    ]
  }

  if (route.path === '/admin/reviews') {
    return [
      {
        selector: '[data-tour="reviews-head"]',
        title: '异常工单双岗制衡复核台',
        description: auth.isAdmin
          ? '围栏偏离、时长异常或低星评价工单已暂停结算，可在此切换「待人工复核 / 全部记录」集中把关。'
          : '您负责对本网格异常单开展一线核实并提交说明，最终时间币裁定与结算权归居委会管理员。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="reviews-stream"]',
        title: '水印现场照与 200m 电子围栏证据流',
        description: '左栏可点击放大带时间网格水印的完工现场照并核对电子围栏实测刻度，右栏对照风控标签与网格员说明做出裁定或上报。',
        placement: 'bottom'
      }
    ]
  }

  if (route.path === '/admin/timebank') {
    return [
      {
        selector: '[data-tour="tb-kpi"]',
        title: '时间银行与爱心驿站核心指标',
        description: '一屏掌握待核销物资单、在架爱心物资总库存以及不可篡改账务流水规模。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="tb-tabs"]',
        title: '核销台 / 物资目录 / 账务流水切换',
        description: auth.isAdmin
          ? '可自由切换线下核销台、爱心物资卡片目录补货，以及管理员专属的困难补贴定向发放与全量账务流水。'
          : '可切换线下核销台与爱心驿站物资目录；补贴发放与物资改价由居委会管理员统筹。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="tb-cabin"]',
        title: '8 位核销码快速核验舱',
        description: '输入居民手机上的 8 位兑换核销码（或直接点击下方表格中的待核销码自动填入），即可核销发放实物并留痕。',
        placement: 'bottom'
      }
    ]
  }

  if (route.path === '/admin/system') {
    return [
      {
        selector: '[data-tour="sys-tabs"]',
        title: '算法调参 / 敏感审计 / 多角色权限切换',
        description: '可随时在「推荐算法调参、敏感查阅审计日志、多角色 RBAC」三大治理模块间切换，实时治理全社区规则。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="sys-presets"]',
        title: '一键切换调度场景策略预设',
        description: '提供「均衡推荐 / 紧急就近优先 / 失能护理优先」三套实战策略，点击即可瞬间重置四维权重比例。',
        placement: 'bottom'
      },
      {
        selector: '[data-tour="sys-radar"]',
        title: '实时联动 SVG 四维策略雷达',
        description: '拖动左侧任意滑块或切换预设，右侧雷达多边形与策略解读实时形变预览，直观掌握派单重心。',
        placement: 'left'
      },
      {
        selector: '[data-tour="sys-save"]',
        title: '归一化校验与 Redis 实时生效',
        description: '四项权重之和严格等于 1.00 时即可保存，系统实时刷新 Redis 缓存并在下一次智能派单立即生效。',
        placement: 'top'
      }
    ]
  }

  return [
    {
      selector: '[data-tour="admin-sidebar"]',
      title: '按角色定制的清晰导航菜单',
      description: auth.isAdmin
        ? '居委会管理员统筹全社区：可切换态势大屏、审异常终审、管公益补贴与算法权重。'
        : '网格员菜单聚焦本网格执行：建档、代下单、现场核实与驿站核销一目了然。',
      placement: 'right'
    },
    {
      selector: '[data-tour="admin-header"]',
      title: '随时重看引导、开关动效与查阅手册',
      description: '忘记任何按钮怎么用，随时点右上角「新手引导」或「使用手册」即可按步骤对照操作。',
      placement: 'bottom'
    }
  ]
})

function replayCurrentTour() {
  tourRef.value?.start(true)
}

function goDefaultHome() {
  router.push(auth.isAdmin ? '/admin/dashboard' : '/admin/grid-workbench')
}

async function handleLogout() {
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
  background: #f0f4fa;
}

.admin-aside {
  position: sticky;
  top: 0;
  height: 100vh;
  background: #ffffff;
  border-right: 1px solid #dbe4f0;
  border-top: 3px solid #1e40af;
  display: flex;
  flex-direction: column;
  padding: 0 12px 18px;
}

.brand {
  height: 60px;
  padding: 0 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  cursor: pointer;
  border-bottom: 1px solid #e2e8f0;
  margin-bottom: 12px;
}

.brand-left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.brand-seal {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #1e40af;
  color: #ffffff;
  font-size: 15px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.brand-wordmark {
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #1e40af;
}

.brand-role-note {
  font-size: 12px;
  color: #475569;
  font-weight: 600;
  background: #f1f5f9;
  padding: 2px 8px;
  border-radius: 999px;
}

.modern-menu {
  border-right: none !important;
  background: transparent !important;
  flex: 1;
}

.menu-ico {
  margin-right: 9px;
  flex-shrink: 0;
}

.modern-menu :deep(.el-menu-item) {
  position: relative;
  height: 44px;
  line-height: 44px;
  border-radius: 10px;
  margin-bottom: 4px;
  padding: 0 12px !important;
  color: #334155;
  font-size: 14px;
  font-weight: 500;
  transition: background-color 160ms var(--ease-out), color 160ms var(--ease-out), transform 160ms var(--ease-out);
}

.modern-menu :deep(.el-menu-item:hover) {
  background: #f1f5f9 !important;
  color: #0f172a;
  transform: translateX(2px);
}

.modern-menu :deep(.el-menu-item.is-active) {
  background: #eff6ff !important;
  color: #1e40af !important;
  font-weight: 700;
}

.modern-menu :deep(.el-menu-item.is-active::before) {
  content: "";
  position: absolute;
  left: 0;
  top: 9px;
  bottom: 9px;
  width: 3.5px;
  border-radius: 0 4px 4px 0;
  background: #1e40af;
}

.aside-footer {
  margin-top: auto;
  padding: 14px 8px 0;
  border-top: 1px solid #e2e8f0;
}

.aside-account {
  display: flex;
  align-items: center;
  gap: 10px;
}

.acct-avatar {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #eff6ff;
  color: #1e40af;
  font-weight: 800;
  font-size: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.acct-meta strong {
  display: block;
  font-size: 13.5px;
  font-weight: 700;
  color: #0f172a;
}

.acct-meta span {
  display: block;
  font-size: 11.5px;
  color: #64748b;
  margin-top: 1px;
}

.aside-links {
  margin-top: 12px;
  display: flex;
  gap: 14px;
  padding-left: 2px;
}

.text-action {
  appearance: none;
  border: none;
  background: transparent;
  padding: 0;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  color: #475569;
  cursor: pointer;
}

.text-action:hover {
  color: #1e40af;
}

.admin-body {
  min-width: 0;
}

.admin-header {
  height: 60px !important;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #dbe4f0;
  border-top: 3px solid #1e40af;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  gap: 12px;
}

.header-context {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.context-title {
  font-size: 16px;
  font-weight: 800;
  color: #0f172a;
  white-space: nowrap;
}

.role-scope-chip {
  font-size: 11.5px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
  white-space: nowrap;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: nowrap;
  flex-shrink: 0;
}

.header-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #0f172a;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  height: 34px;
  padding: 0 11px;
  border-radius: 8px;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 150ms ease, border-color 150ms ease, color 150ms ease, transform 150ms ease;
}

.header-btn:hover {
  background: #f8fafc;
  border-color: #94a3b8;
  transform: translateY(-1px);
}

.header-btn.is-accent {
  background: #1e40af;
  border-color: #1e40af;
  color: #ffffff;
}

.header-btn.is-accent:hover {
  background: #1d4ed8;
}

.header-btn.is-danger:hover {
  color: #dc2626;
  border-color: #fca5a5;
  background: #fef2f2;
}

.admin-main {
  background: #f0f4fa;
  padding: 20px 24px 28px;
}
</style>
