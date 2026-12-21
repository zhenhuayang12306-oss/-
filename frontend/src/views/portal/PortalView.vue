<template>
  <div class="portal-page">
    <!-- 政务官网标准顶栏（借鉴全国养老服务信息平台 + 民政部官网） -->
    <header class="gov-topbar">
      <div class="gov-container topbar-inner">
        <a href="#top" class="gov-brand">
          <span class="brand-seal" aria-hidden="true">邻</span>
          <div class="brand-text">
            <strong>时邻 · 智慧社区居家养老互助平台</strong>
            <span>面向街道办、社区居委会与居家老人家庭的一体化养老互助方案</span>
          </div>
        </a>

        <nav class="gov-nav" aria-label="主导航">
          <a href="#highlights">核心价值</a>
          <a href="#topics">专题场景</a>
          <a href="#roles">五角色协同</a>
        </nav>

        <div class="topbar-actions">
          <button type="button" class="top-btn top-btn--care" @click="quickLogin('elder01')">
            切换长辈体验版
          </button>
          <button type="button" class="top-btn" @click="guideOpen = true">
            使用手册
          </button>
          <button type="button" class="top-btn top-btn--primary" @click="goWorkspaceOrLogin">
            {{ auth.isLoggedIn ? '进入工作台' : '登录系统' }}
          </button>
        </div>
      </div>
    </header>

    <!-- 2.5D 滚轮驱动双幕穿梭视差序幕（Sticky 220vh 轨道：滚轮推动镜头穿过松枝飞入庭院，再切入邻里茶叙） -->
    <section
      id="top"
      ref="cinemaTrackRef"
      class="cinema-track"
      @mousemove="onHeroPointerMove"
      @mouseleave="onHeroPointerLeave"
    >
      <div class="cinema-sticky">
        <div class="cinema-viewport">
          <!-- ==================== 第一幕：阳光康养庭院 2.5D 三层穿插 ==================== -->
          <div class="act-layer" :style="act1WrapStyle">
            <!-- Plane 1: z-scene 远景康养庭院 -->
            <div class="plane-mouse" :style="bgMouseStyle">
              <img
                src="/assets/portal/scene-cover.jpg"
                alt="现代化智慧社区居家养老服务驿站庭院实景"
                class="cinema-img"
                :style="act1BgScrollStyle"
              />
            </div>

            <div class="hero-scrim" aria-hidden="true"></div>

            <!-- Plane 2: z-mid 巨型品牌字穿插在庭院与松枝之间 -->
            <div class="plane-mouse plane-mid-wrap" :style="midMouseStyle" aria-hidden="true">
              <div class="hero-z-watermark" :style="act1WatermarkScrollStyle">时邻</div>
            </div>

            <!-- Plane 3: z-near 原生 RGBA 透明松枝前景（滚轮推动急速放大推离镜头 + 反向鼠标视差） -->
            <div class="plane-mouse plane-fg-wrap" :style="fgMouseStyle" aria-hidden="true">
              <img
                src="/assets/portal/layer-cover-fg.png"
                alt=""
                class="cinema-fg-img"
                :style="act1FgScrollStyle"
              />
            </div>

            <!-- 第一幕文字内容 -->
            <div class="gov-container hero-inner" :style="act1CopyStyle">
              <div class="hero-content">
                <span class="hero-tag">智慧社区居家养老 · 时间银行与网格协同治理</span>
                <h1>让社区每一位无手机高龄老人<br />都看得见、叫得应、有保障</h1>
                <p class="hero-lead">
                  专为街道办、居委会与民政养老驿站打造。以「无手机老人健康档案 + 时间银行双账本 + 居委会/网格员双岗分权 + 离线地理围栏风控」，低成本撬动社区邻里互助。
                </p>
                <div class="hero-cta">
                  <a href="#roles" class="hero-btn hero-btn--primary">一键选择角色演示体验</a>
                  <button type="button" class="hero-btn hero-btn--ghost" @click="guideOpen = true">
                    查看新手操作指南
                  </button>
                </div>
              </div>
            </div>
          </div>

          <!-- ==================== 第二幕：时间银行邻里茶叙（滚轮继续下划丝滑切入） ==================== -->
          <div class="act-layer act-layer--2" :style="act2WrapStyle">
            <div class="plane-mouse" :style="bgMouseStyle">
              <img
                src="/assets/portal/scene-timebank.jpg"
                alt="社区志愿者与居家老人室内温情陪伴交流"
                class="cinema-img cinema-img--act2"
                :style="act2BgScrollStyle"
              />
            </div>
            <div class="act2-scrim" aria-hidden="true"></div>

            <div class="gov-container hero-inner act2-inner" :style="act2CopyStyle">
              <div class="act2-content">
                <span class="hero-tag">时间银行 · 存下今日志愿善意，兑换明日体面养老</span>
                <h2>每一小时邻里陪伴<br />都被精准折算、透明留痕</h2>
                <p class="hero-lead">
                  年轻志愿者与子女通过助餐、陪诊、保洁积累可流通时间币与终身荣誉工时；可实时亲情转赠父母账户，也可凭 8 位核销码在社区爱心驿站兑换米面粮油。
                </p>
                <div class="hero-cta">
                  <a href="#roles" class="hero-btn hero-btn--primary">立即进入五角色体验</a>
                  <a href="#topics" class="hero-btn hero-btn--ghost">浏览四大落地场景</a>
                </div>
              </div>
            </div>
          </div>

          <!-- 底部实时滚动进度条 + 跳过序幕按钮 -->
          <div class="cinema-hud">
            <div class="hud-progress-wrap">
              <span class="hud-label">{{ scrollProgress < 0.5 ? '第一幕 · 步入康养社区' : '第二幕 · 邻里时间银行' }}</span>
              <div class="hud-bar">
                <div class="hud-fill" :style="{ transform: `scaleX(${Math.max(0.06, scrollProgress)})` }"></div>
              </div>
              <span class="hud-pct num-tabular">{{ Math.round(scrollProgress * 100) }}%</span>
            </div>
            <a href="#highlights" class="hud-skip">直达功能总览 ↓</a>
          </div>
        </div>
      </div>
    </section>

    <!-- 采购价值四栏核验带（直击居委会采购决策者最关心的 4 件事） -->
    <section id="highlights" class="proof-strip">
      <div class="gov-container proof-grid">
        <div class="proof-item">
          <strong>无手机高龄零遗漏</strong>
          <p>网格员上门建档并自动开通时间银行与月度公益补贴，子女与网格员双通道代客下单。</p>
        </div>
        <div class="proof-item">
          <strong>居委会与网格员权责分明</strong>
          <p>网格员包片核实与驿站核销，居委会管理员看全社区态势大屏并握有唯一资金终审权。</p>
        </div>
        <div class="proof-item">
          <strong>时间银行财务级防双花</strong>
          <p>时间币与终身荣誉工时双指标单账本，乐观锁事务加不可篡改流水，账目经得起审计。</p>
        </div>
        <div class="proof-item">
          <strong>100% 离线零地图年费</strong>
          <p>内置社区楼栋经纬度与 Haversine 四维可解释派单算法，不依赖外部收费地图 API。</p>
        </div>
      </div>
    </section>

    <!-- 4 列经典官方“实景底图 + 醒目大字”专题横幅（借鉴民政部官网首页专题条） -->
    <section id="topics" class="topics-section">
      <div class="gov-container">
        <div class="sec-head">
          <div>
            <h2>社区真实落地场景专题</h2>
            <p>围绕居家养老高频刚需设计的四大业务闭环，点击卡片可直接进入对应角色体验</p>
          </div>
          <button type="button" class="sec-link-btn" @click="guideOpen = true">打开完整功能说明</button>
        </div>

        <div class="topic-grid">
          <article class="topic-banner" @click="quickLogin('grid01')">
            <img src="/assets/real/card-elder-home.jpg" alt="居家中国长辈室内日常交流实景" />
            <div class="topic-scrim"></div>
            <div class="topic-copy">
              <span class="topic-pill">网格一线兜底</span>
              <h3>无手机高龄老人建档与代办</h3>
              <p>网格员包片管理 3 栋楼，上门采集档案、一键代下单，跨网信息自动脱敏保护。</p>
            </div>
          </article>

          <article class="topic-banner" @click="quickLogin('zhang_family')">
            <img src="/assets/real/card-family-care.jpg" alt="中国家庭三代同堂居民楼门口实景" />
            <div class="topic-scrim"></div>
            <div class="topic-copy">
              <span class="topic-pill">代际互助循环</span>
              <h3>时间银行双账本与亲情转赠</h3>
              <p>子女兼任社区志愿者赚取时间币，可实时转赠父母抵扣服务或在爱心驿站兑换粮油。</p>
            </div>
          </article>

          <article class="topic-banner" @click="quickLogin('vol01')">
            <img src="/assets/portal/scene-timebank.jpg" alt="社区志愿者与居家老人室内温情陪伴交流" style="object-position: 28% center" />
            <div class="topic-scrim"></div>
            <div class="topic-copy">
              <span class="topic-pill">防作弊履约</span>
              <h3>高并发抢单与水印围栏签出</h3>
              <p>Redisson 分布式锁杜绝超抢，上门签入校验楼栋围栏，完工现场照自动加盖时间网格水印。</p>
            </div>
          </article>

          <article class="topic-banner" @click="quickLogin('admin')">
            <img src="/assets/real/card-garden-care.jpg" alt="社区绿植庭院康养陪伴实景" />
            <div class="topic-scrim"></div>
            <div class="topic-copy">
              <span class="topic-pill">居委会一网统管</span>
              <h3>态势指挥大屏与异常终审</h3>
              <p>4 网格 12 楼栋热力下钻、交互式照护画像环形图与红榜风控终审闭环，支持日光/夜间双模式。</p>
            </div>
          </article>
        </div>
      </div>
    </section>

    <!-- 五角色协同与一键演示体验区（让采购方 30 秒看懂每个人怎么用） -->
    <section id="roles" class="roles-section">
      <div class="gov-container">
        <div class="sec-head">
          <div>
            <h2>五角色协同全景 · 一键免密演示体验</h2>
            <p>所有演示账号均预置完整社区档案、真实工单与时间银行账务（统一密码 123456），进入后自动开启聚光灯新手引导</p>
          </div>
          <router-link to="/login" class="sec-link-btn">前往标准账号登录页</router-link>
        </div>

        <div class="roles-grid">
          <article
            v-for="r in demoRoles"
            :key="r.username"
            class="role-card"
            role="button"
            tabindex="0"
            @click="quickLogin(r.username)"
            @keydown.enter.prevent="quickLogin(r.username)"
          >
            <div class="role-card-top">
              <span class="role-tag" :class="r.badgeClass">{{ r.scope }}</span>
              <span class="role-account">{{ r.username }}</span>
            </div>
            <h3>{{ r.title }}</h3>
            <p class="role-desc">{{ r.summary }}</p>
            <ul class="role-steps">
              <li v-for="(st, i) in r.highlights" :key="i">{{ st }}</li>
            </ul>
            <button
              type="button"
              class="role-enter-btn"
              :disabled="loadingUser === r.username"
              @click.stop="quickLogin(r.username)"
            >
              {{ loadingUser === r.username ? '正在登录...' : '以此身份一键体验' }}
            </button>
          </article>
        </div>
      </div>
    </section>

    <footer class="gov-footer">
      <div class="gov-container footer-inner">
        <div>
          <strong>时邻 · 智慧社区居家养老互助服务系统</strong>
          <p>Spring Boot 3 + Vue 3 + MySQL 8 + Redis 7 · 支持 100% 离线部署与政务适老化改造</p>
        </div>
        <div class="footer-links">
          <button type="button" class="footer-btn" @click="guideOpen = true">操作指引手册</button>
          <router-link to="/login" class="footer-btn">统一登录入口</router-link>
        </div>
      </div>
    </footer>

    <GuideDrawer v-model="guideOpen" :show-replay-tour="false" />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'
import { defaultHomeForAuth } from '@/router'
import GuideDrawer from '@/components/GuideDrawer.vue'

const router = useRouter()
const auth = useAuthStore()
const care = useElderCareStore()

const guideOpen = ref(false)
const loadingUser = ref('')

// 2.5D 滚轮驱动 + 鼠标景深视差状态（外层管鼠标偏移，内层管滚轮穿梭，彻底解耦零冲突）
const cinemaTrackRef = ref<HTMLElement | null>(null)
const scrollProgress = ref(0)
const pointerTarget = { x: 0, y: 0 }
const pointerSmooth = reactive({ x: 0, y: 0 })

let rafId = 0

function clamp01(v: number) {
  return Math.max(0, Math.min(1, v))
}

function measureScrollProgress() {
  const track = cinemaTrackRef.value
  if (!track) return
  const rect = track.getBoundingClientRect()
  const stickyH = Math.max(1, window.innerHeight - 70)
  const scrollable = Math.max(1, track.offsetHeight - stickyH)
  const scrolled = 70 - rect.top
  scrollProgress.value = clamp01(scrolled / scrollable)
}

function tickParallax() {
  pointerSmooth.x += (pointerTarget.x - pointerSmooth.x) * 0.1
  pointerSmooth.y += (pointerTarget.y - pointerSmooth.y) * 0.1
  measureScrollProgress()
  rafId = window.requestAnimationFrame(tickParallax)
}

function onHeroPointerMove(e: MouseEvent) {
  const rect = cinemaTrackRef.value?.getBoundingClientRect()
  if (!rect) return
  pointerTarget.x = ((e.clientX - rect.left) / Math.max(1, rect.width) - 0.5) * 2
  pointerTarget.y = ((e.clientY - Math.max(0, rect.top)) / Math.max(1, window.innerHeight) - 0.5) * 2
}

function onHeroPointerLeave() {
  pointerTarget.x = 0
  pointerTarget.y = 0
}

// 鼠标景深偏移（远景慢移、中景中移、近景松枝反向 2.5x 移）
const bgMouseStyle = computed(() => ({
  transform: `translate3d(${(-pointerSmooth.x * 16).toFixed(1)}px, ${(-pointerSmooth.y * 10).toFixed(1)}px, 0)`
}))
const midMouseStyle = computed(() => ({
  transform: `translate3d(${(pointerSmooth.x * 22).toFixed(1)}px, ${(pointerSmooth.y * 12).toFixed(1)}px, 0)`
}))
const fgMouseStyle = computed(() => ({
  transform: `translate3d(${(pointerSmooth.x * 42).toFixed(1)}px, ${(pointerSmooth.y * 24).toFixed(1)}px, 0)`
}))

// 第一幕滚轮穿梭（p: 0 -> 0.58，松枝大幅放大推离并柔焦，庭院拉近，文字上浮淡出）
const act1T = computed(() => clamp01(scrollProgress.value / 0.58))
const act1WrapStyle = computed(() => ({
  opacity: scrollProgress.value < 0.72 ? 1 : clamp01(1 - (scrollProgress.value - 0.72) / 0.18),
  pointerEvents: (scrollProgress.value < 0.5 ? 'auto' : 'none') as 'auto' | 'none'
}))
const act1BgScrollStyle = computed(() => {
  const t = act1T.value
  return {
    transform: `scale(${(1.06 + t * 0.22).toFixed(3)}) translate3d(0, ${(t * -28).toFixed(1)}px, 0)`
  }
})
const act1WatermarkScrollStyle = computed(() => {
  const t = act1T.value
  return {
    transform: `translate3d(0, ${(t * -90).toFixed(1)}px, 0) scale(${(1 + t * 0.18).toFixed(3)})`,
    opacity: Number(Math.max(0, 0.26 - t * 0.26).toFixed(3))
  }
})
const act1FgScrollStyle = computed(() => {
  const t = act1T.value
  const blurPx = t > 0.15 ? ((t - 0.15) * 8).toFixed(1) : '0'
  return {
    transform: `scale(${(1.04 + t * 0.68).toFixed(3)}) translate3d(0, ${(t * 95).toFixed(1)}px, 0)`,
    opacity: Number(Math.max(0, 0.96 - t * 1.15).toFixed(3)),
    filter: Number(blurPx) > 0.2 ? `blur(${blurPx}px)` : 'none'
  }
})
const act1CopyStyle = computed(() => {
  const t = clamp01(scrollProgress.value / 0.42)
  return {
    transform: `translate3d(0, ${(t * -60).toFixed(1)}px, 0)`,
    opacity: Number(Math.max(0, 1 - t * 1.15).toFixed(3))
  }
})

// 第二幕滚轮切入（p: 0.45 -> 1.00，邻里茶叙自下而上剪裁揭幕 + 2.5D 景深缓退）
const act2T = computed(() => clamp01((scrollProgress.value - 0.42) / 0.42))
const act2WrapStyle = computed(() => {
  const t = act2T.value
  const clipTop = ((1 - t) * 100).toFixed(2)
  return {
    clipPath: `inset(${clipTop}% 0 0 0)`,
    opacity: t > 0.01 ? 1 : 0,
    pointerEvents: (t > 0.6 ? 'auto' : 'none') as 'auto' | 'none'
  }
})
const act2BgScrollStyle = computed(() => {
  const t = act2T.value
  return {
    transform: `scale(${(1.18 - t * 0.12).toFixed(3)}) translate3d(0, ${((1 - t) * 32).toFixed(1)}px, 0)`
  }
})
const act2CopyStyle = computed(() => {
  const t = clamp01((scrollProgress.value - 0.56) / 0.28)
  return {
    transform: `translate3d(0, ${((1 - t) * 36).toFixed(1)}px, 0)`,
    opacity: Number(t.toFixed(3))
  }
})

onMounted(() => {
  measureScrollProgress()
  rafId = window.requestAnimationFrame(tickParallax)
})

onBeforeUnmount(() => {
  if (rafId) window.cancelAnimationFrame(rafId)
})

const demoRoles = [
  {
    username: 'admin',
    title: '居委会管理员',
    scope: '全社区统筹与终审',
    badgeClass: 'is-blue',
    summary: '面向全社区 4 网格统筹监管，掌管资金补贴、规则权重与异常风控唯一终审权。',
    highlights: [
      '直达全社区 Bento 动态态势大屏',
      '结合网格员核实说明裁定异常工单',
      '明文查阅老人敏感信息强制留痕审计'
    ]
  },
  {
    username: 'grid01',
    title: '社区网格员',
    scope: '锁定第一网格一线',
    badgeClass: 'is-green',
    summary: '包片负责第一网格 1–3 号楼，专注上门代建档、代下单、现场核实与驿站发物资。',
    highlights: [
      '直达专属「本网格一线工作台」',
      '本网联系方式可见，跨网自动隔离脱敏',
      '提交异常现场核实说明，无资金终审权'
    ]
  },
  {
    username: 'vol01',
    title: '五星志愿者',
    scope: '公海抢单与履约',
    badgeClass: 'is-amber',
    summary: '在移动端任务池并发安全抢单，上门完成地理围栏签入与水印现场照签出。',
    highlights: [
      '仅履约期间可见老人门牌与电话',
      '服务时长自动折算可流通时间币',
      '终身荣誉工时计入大屏志愿红榜'
    ]
  },
  {
    username: 'zhang_family',
    title: '子女兼志愿者',
    scope: '亲情代办复合身份',
    badgeClass: 'is-blue',
    summary: '既可帮家中无手机父母远程预约服务、验收现场照，也能做志愿把时间币转赠父母。',
    highlights: [
      '亲情绑定经审核后支持代父母下单',
      '时间币实时亲情转赠父母独立账户',
      '随时在手机端查验完工水印照片'
    ]
  },
  {
    username: 'elder01',
    title: '居家老人（长辈版）',
    scope: '大字高对比关怀端',
    badgeClass: 'is-green',
    summary: '默认开启超大字号、高对比、超大触控热区的「长辈关怀模式」，两步完成求助。',
    highlights: [
      '一键切换普通版 / 长辈大字关怀版',
      '下单优先消耗月度社区公益补贴',
      '简单直观查看服务进度与完工评价'
    ]
  }
]

function goWorkspaceOrLogin() {
  if (auth.isLoggedIn) {
    router.push(defaultHomeForAuth(auth))
  } else {
    router.push('/login')
  }
}

async function quickLogin(username: string) {
  loadingUser.value = username
  try {
    const res: any = await authApi.login({ username, password: '123456' })
    const { accessToken, user } = res.data
    auth.setSession(accessToken, user)
    care.setEnabled(!!user.elderCareMode, false)
    ElMessage.success(`已切换为「${user.realName}」进入系统`)
    router.push(defaultHomeForAuth(auth))
  } finally {
    loadingUser.value = ''
  }
}
</script>

<style scoped>
.portal-page {
  min-height: 100vh;
  background: #f4f7fb;
  color: #0f172a;
}

.gov-container {
  width: 100%;
  max-width: 1320px;
  margin-inline: auto;
  padding-inline: 28px;
}

/* 顶部政务导航栏 */
.gov-topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #dbe4f0;
  border-top: 3px solid #1e40af;
}

.topbar-inner {
  height: 70px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.gov-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  text-decoration: none;
  color: inherit;
}

.brand-seal {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: #1e40af;
  color: #ffffff;
  font-size: 20px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.brand-text strong {
  display: block;
  font-size: 16.5px;
  font-weight: 800;
  color: #0f172a;
  line-height: 1.2;
}

.brand-text span {
  display: block;
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}

.gov-nav {
  display: flex;
  align-items: center;
  gap: 24px;
}

.gov-nav a {
  text-decoration: none;
  color: #334155;
  font-size: 14.5px;
  font-weight: 600;
  white-space: nowrap;
}

.gov-nav a:hover {
  color: #1e40af;
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.top-btn {
  appearance: none;
  height: 36px;
  padding: 0 14px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #0f172a;
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 150ms ease, border-color 150ms ease;
}

.top-btn:hover {
  background: #f1f5f9;
  border-color: #94a3b8;
}

.top-btn--care {
  background: #eff6ff;
  border-color: #93c5fd;
  color: #1d4ed8;
}

.top-btn--care:hover {
  background: #dbeafe;
}

.top-btn--primary {
  background: #1e40af;
  border-color: #1e40af;
  color: #ffffff;
}

.top-btn--primary:hover {
  background: #1d4ed8;
}

/* 2.5D 滚轮驱动双幕穿梭视差舞台（Sticky 220vh 轨道） */
.cinema-track {
  position: relative;
  height: 225vh;
  background: #0f2347;
}

.cinema-sticky {
  position: sticky;
  top: 70px;
  height: calc(100vh - 70px);
  min-height: 520px;
  width: 100%;
}

.cinema-viewport {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background: #0f2347;
}

.act-layer {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  will-change: opacity, clip-path;
}

.act-layer--2 {
  z-index: 8;
}

.plane-mouse {
  position: absolute;
  inset: -4%;
  width: 108%;
  height: 108%;
  pointer-events: none;
  will-change: transform;
}

.plane-mid-wrap {
  z-index: 3;
}

.plane-fg-wrap {
  z-index: 4;
}

.cinema-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center 62%;
  will-change: transform;
}

.cinema-img--act2 {
  object-position: 28% center;
}

.hero-scrim {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: linear-gradient(
    95deg,
    rgba(13, 30, 66, 0.86) 0%,
    rgba(18, 43, 94, 0.68) 46%,
    rgba(15, 23, 42, 0.18) 100%
  );
  pointer-events: none;
}

.act2-scrim {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: linear-gradient(
    265deg,
    rgba(13, 30, 66, 0.90) 0%,
    rgba(18, 43, 94, 0.72) 48%,
    rgba(15, 23, 42, 0.14) 100%
  );
  pointer-events: none;
}

.hero-z-watermark {
  position: absolute;
  right: 8%;
  bottom: 14%;
  font-size: clamp(110px, 14vw, 200px);
  font-weight: 900;
  letter-spacing: 0.08em;
  line-height: 1;
  color: rgba(255, 255, 255, 0.26);
  user-select: none;
  pointer-events: none;
  will-change: transform, opacity;
}

.cinema-fg-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center bottom;
  will-change: transform, opacity, filter;
}

.hero-inner {
  position: relative;
  z-index: 5;
  padding-block: 48px;
  will-change: transform, opacity;
}

.act2-inner {
  display: flex;
  justify-content: flex-end;
}

.act2-content {
  max-width: 600px;
  color: #ffffff;
}

.act2-content h2 {
  margin: 0;
  font-size: clamp(28px, 3.4vw, 42px);
  font-weight: 800;
  line-height: 1.24;
  color: #ffffff;
}

/* 底部 2.5D 视差进度 HUD */
.cinema-hud {
  position: absolute;
  left: 28px;
  right: 28px;
  bottom: 22px;
  z-index: 12;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  pointer-events: none;
}

.hud-progress-wrap {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 7px 14px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.62);
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, 0.18);
  color: #f8fafc;
  font-size: 12.5px;
  font-weight: 600;
}

.hud-bar {
  width: 88px;
  height: 4px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.22);
  overflow: hidden;
}

.hud-fill {
  width: 100%;
  height: 100%;
  background: #60a5fa;
  transform-origin: left center;
}

.hud-pct {
  color: #93c5fd;
  font-size: 12px;
  min-width: 32px;
  text-align: right;
}

.hud-skip {
  pointer-events: auto;
  padding: 7px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, 0.28);
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 600;
  text-decoration: none;
  transition: background-color 150ms ease;
}

.hud-skip:hover {
  background: rgba(255, 255, 255, 0.28);
}

.hero-content {
  max-width: 680px;
  color: #ffffff;
}

.hero-tag {
  display: inline-block;
  padding: 5px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.28);
  font-size: 13px;
  font-weight: 600;
  color: #e0e7ff;
  margin-bottom: 18px;
}

.hero-content h1 {
  margin: 0;
  font-size: clamp(30px, 3.6vw, 44px);
  font-weight: 800;
  line-height: 1.24;
  letter-spacing: -0.02em;
  color: #ffffff;
}

.hero-lead {
  margin: 18px 0 0;
  font-size: 16px;
  line-height: 1.7;
  color: #e2e8f0;
}

.hero-cta {
  margin-top: 28px;
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
}

.hero-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 46px;
  padding: 0 24px;
  border-radius: 10px;
  font-family: inherit;
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;
  cursor: pointer;
  white-space: nowrap;
  transition: transform 150ms ease, background-color 150ms ease;
}

.hero-btn--primary {
  background: #ffffff;
  color: #1e40af;
  border: none;
}

.hero-btn--primary:hover {
  background: #eff6ff;
  transform: translateY(-1px);
}

.hero-btn--ghost {
  background: rgba(255, 255, 255, 0.14);
  color: #ffffff;
  border: 1px solid rgba(255, 255, 255, 0.45);
}

.hero-btn--ghost:hover {
  background: rgba(255, 255, 255, 0.24);
}

/* 采购核验四栏带 */
.proof-strip {
  background: #ffffff;
  border-bottom: 1px solid #dbe4f0;
  padding-block: 26px;
}

.proof-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 24px;
}

.proof-item {
  border-left: 3px solid #1e40af;
  padding-left: 14px;
}

.proof-item strong {
  display: block;
  font-size: 15.5px;
  font-weight: 700;
  color: #0f172a;
}

.proof-item p {
  margin: 6px 0 0;
  font-size: 13px;
  color: #475569;
  line-height: 1.55;
}

/* 通用区块头 */
.topics-section,
.roles-section {
  padding-block: 52px;
}

.roles-section {
  background: #ffffff;
  border-top: 1px solid #dbe4f0;
}

.sec-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  margin-bottom: 24px;
  flex-wrap: wrap;
}

.sec-head h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  color: #0f172a;
}

.sec-head p {
  margin: 6px 0 0;
  font-size: 14px;
  color: #475569;
}

.sec-link-btn {
  appearance: none;
  border: 1px solid #1e40af;
  background: #ffffff;
  color: #1e40af;
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 600;
  padding: 8px 16px;
  border-radius: 8px;
  text-decoration: none;
  cursor: pointer;
  white-space: nowrap;
}

.sec-link-btn:hover {
  background: #eff6ff;
}

/* 4 列官方“实景底图 + 醒目大字”专题横幅 */
.topic-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
}

.topic-banner {
  position: relative;
  height: 290px;
  border-radius: 14px;
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: flex-end;
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.08);
  transition: transform 200ms ease, box-shadow 200ms ease;
}

.topic-banner:hover {
  transform: translateY(-4px);
  box-shadow: 0 14px 28px rgba(30, 64, 175, 0.18);
}

.topic-banner img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 350ms ease;
}

.topic-banner:hover img {
  transform: scale(1.04);
}

.topic-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.08) 0%,
    rgba(15, 23, 42, 0.45) 45%,
    rgba(13, 30, 66, 0.92) 100%
  );
}

.topic-copy {
  position: relative;
  z-index: 2;
  padding: 20px;
  color: #ffffff;
}

.topic-pill {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 999px;
  background: #2563eb;
  color: #ffffff;
  margin-bottom: 8px;
}

.topic-copy h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.3;
}

.topic-copy p {
  margin: 7px 0 0;
  font-size: 13px;
  line-height: 1.55;
  color: #e2e8f0;
}

/* 五角色协同卡片 */
.roles-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 16px;
}

.role-card {
  background: #f8fafc;
  border: 1px solid #dbe4f0;
  border-radius: 14px;
  padding: 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  cursor: pointer;
  transition: border-color 160ms ease, transform 160ms ease, box-shadow 160ms ease;
}

.role-card:hover {
  border-color: #1e40af;
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(30, 64, 175, 0.08);
}

.role-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}

.role-tag {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
}
.role-tag.is-blue { background: #dbeafe; color: #1e40af; }
.role-tag.is-green { background: #dcfce7; color: #166534; }
.role-tag.is-amber { background: #fef3c7; color: #92400e; }

.role-account {
  font-family: "IBM Plex Mono", ui-monospace, monospace;
  font-size: 11.5px;
  color: #64748b;
}

.role-card h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
  color: #0f172a;
}

.role-desc {
  margin: 0;
  font-size: 13px;
  color: #475569;
  line-height: 1.55;
}

.role-steps {
  margin: 4px 0 0;
  padding-left: 16px;
  font-size: 12.5px;
  color: #334155;
  line-height: 1.65;
  flex: 1;
}

.role-enter-btn {
  appearance: none;
  margin-top: 8px;
  height: 38px;
  padding: 0 12px;
  border-radius: 9px;
  border: 1px solid #1e40af;
  background: #1e40af;
  color: #ffffff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color 150ms ease;
}

.role-enter-btn:hover {
  background: #1d4ed8;
}

.role-enter-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 底部政务页脚 */
.gov-footer {
  background: #0f2347;
  color: #cbd5e1;
  padding-block: 28px;
}

.footer-inner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.gov-footer strong {
  display: block;
  font-size: 15px;
  color: #ffffff;
}

.gov-footer p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #94a3b8;
}

.footer-links {
  display: flex;
  gap: 12px;
}

.footer-btn {
  appearance: none;
  border: 1px solid rgba(255, 255, 255, 0.3);
  background: transparent;
  color: #ffffff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 8px;
  text-decoration: none;
  cursor: pointer;
}

.footer-btn:hover {
  background: rgba(255, 255, 255, 0.12);
}

@media (max-width: 1180px) {
  .proof-grid,
  .topic-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .roles-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .gov-nav {
    display: none;
  }
}

@media (max-width: 640px) {
  .proof-grid,
  .topic-grid,
  .roles-grid {
    grid-template-columns: 1fr;
  }
  .brand-text span {
    display: none;
  }
}
</style>
