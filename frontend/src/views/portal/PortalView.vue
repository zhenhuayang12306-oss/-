<template>
  <div class="portal-root" :class="{ 'is-reduced': reducedMotion }">
    <!-- Fixed 16:9 multi-plane 2.5D parallax stage -->
    <div class="stage-fixed" aria-label="时邻智慧社区居家养老互助平台展示">
      <!-- Bar-free corner header: hidden at p = 0, revealed smoothly on scroll -->
      <header
        class="corner-header"
        :class="{ 'is-visible': headerVisible, 'is-dark': onDarkScene }"
        :aria-hidden="!headerVisible"
      >
        <a
          href="#top"
          class="wordmark"
          :tabindex="headerVisible ? 0 : -1"
          @click.prevent="scrollToProgress(0)"
        >
          时邻
        </a>
        <div class="corner-actions">
          <button
            type="button"
            class="cta-ghost"
            :tabindex="headerVisible ? 0 : -1"
            @click="enterQuickRole('elder01')"
          >
            长辈极速体验
          </button>
          <button
            type="button"
            class="cta-solid"
            :tabindex="headerVisible ? 0 : -1"
            @click="goWorkspaceOrLogin"
          >
            {{ auth.isLoggedIn ? '进入工作台' : '登录系统' }}
          </button>
        </div>
      </header>

      <!-- ================================================================
           SCENE 0: Opening Full-Bleed Cover with Z-Sandwiched Giant Title
           ================================================================ -->
      <section
        class="scene-layer scene-cover"
        :style="coverSectionStyle"
        :aria-hidden="progress > 0.44"
      >
        <div class="overscan-frame">
          <!-- z-scene: Architectural courtyard pavilion -->
          <img
            src="/assets/portal/scene-cover.jpg"
            alt="阳光社区庭院与玻璃长亭"
            class="plane-img plane-scene"
            :style="coverSceneStyle"
          />

          <!-- z-mid: Monumental cover title sandwiched behind foreground pines -->
          <div class="cover-title-layer" :style="coverTitleStyle">
            <h1 class="cover-display">时邻</h1>
            <p class="cover-sub">智慧社区居家养老互助与时间银行平台</p>
            <div class="cover-cta-row">
              <button type="button" class="cover-primary-btn" @click="goWorkspaceOrLogin">
                {{ auth.isLoggedIn ? '进入工作台' : '进入系统' }}
              </button>
            </div>
          </div>

          <!-- z-near: Native RGBA foreground pine & camphor branches -->
          <img
            src="/assets/portal/layer-cover-fg.png"
            alt=""
            aria-hidden="true"
            class="plane-img plane-near"
            :style="coverNearStyle"
          />
        </div>
      </section>

      <!-- ================================================================
           SCENE 1: Time Bank & Neighbor Mutual Aid (Clean Curtain Reveal)
           ================================================================ -->
      <section
        class="scene-layer scene-story"
        :style="storySectionStyle"
        :aria-hidden="progress < 0.28 || progress > 0.80"
      >
        <div class="overscan-frame">
          <img
            src="/assets/portal/scene-timebank.jpg"
            alt="年轻志愿者与长辈在明亮社区茶室交流"
            class="plane-img plane-scene"
            :style="storySceneStyle"
          />

          <!-- Editorial copy pocket anchored cleanly over the right sunlit wall -->
          <div class="story-copy-pocket" :style="storyCopyStyle">
            <h2 class="story-heading">把邻里善意存进时间银行</h2>
            <p class="story-body">
              志愿者为高龄与独居长辈提供助餐、陪诊、保洁与代购服务，有效时长按难度折算为可流通时间币，并同步累计终身志愿荣誉工时。
            </p>
            <p class="story-body">
              社区按失能等级发放月度公益补贴兜底冷启动，子女也可随时将志愿所得转赠父母，让互助在真实楼栋间持续循环。
            </p>

            <div class="story-facts num-tabular">
              <div class="fact-col">
                <strong>双指标单账本</strong>
                <span>乐观锁事务与不可篡改流水</span>
              </div>
              <div class="fact-col">
                <strong>离线四维派单</strong>
                <span>距离、技能、评分与负载可解释打分</span>
              </div>
              <div class="fact-col">
                <strong>分级隐私脱敏</strong>
                <span>网格隔离与明文查阅强制审计</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- ================================================================
           SCENE 2: Full-Screen Architectural Finale & Live Entry
           ================================================================ -->
      <section
        class="scene-layer scene-finale"
        :style="finaleSectionStyle"
        :aria-hidden="progress < 0.64"
      >
        <img
          src="/assets/portal/scene-cover.jpg"
          alt=""
          aria-hidden="true"
          class="finale-ambient-img"
          :style="finaleBgStyle"
        />
        <div class="finale-scrim"></div>

        <div class="finale-inner" :style="finaleContentStyle">
          <h2 class="finale-heading">一份健康档案，双端守护全社区</h2>
          <p class="finale-sub">
            居委会大屏统筹态势调度与异常复核，长辈、子女与志愿者在手机端两步完成预约与履约。
          </p>

          <div class="finale-switcher" role="tablist" aria-label="系统双端能力切换">
            <button
              type="button"
              role="tab"
              :aria-selected="finaleTab === 'admin'"
              :class="{ active: finaleTab === 'admin' }"
              @click="finaleTab = 'admin'"
            >
              PC 社区治理端
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="finaleTab === 'mobile'"
              :class="{ active: finaleTab === 'mobile' }"
              @click="finaleTab = 'mobile'"
            >
              长辈与志愿移动端
            </button>
          </div>

          <div v-if="finaleTab === 'admin'" class="finale-grid">
            <div class="finale-item">
              <h3>态势感知大屏</h3>
              <p>聚合老龄人口失能结构、网格工单热力与时间银行活跃度，支持深浅双主题一键切换。</p>
            </div>
            <div class="finale-item">
              <h3>无手机建档与审计</h3>
              <p>网格员代建独立健康档案并开立时间账户，管理员申请查看明文强制留痕审计。</p>
            </div>
            <div class="finale-item">
              <h3>异常风控人工复核</h3>
              <p>地理围栏偏离、时长异常或低星评价自动暂停结算，凭水印现场照裁定入账。</p>
            </div>
          </div>

          <div v-else class="finale-grid">
            <div class="finale-item">
              <h3>长辈大字关怀模式</h3>
              <p>一键切换高对比大字号与超大触控热区，首页两步完成助餐、陪诊或保洁预约。</p>
            </div>
            <div class="finale-item">
              <h3>并发抢单与水印签出</h3>
              <p>Redisson 分布式锁保障零超抢，上门签入校验楼栋围栏，完工照自动加盖时间与网格水印。</p>
            </div>
            <div class="finale-item">
              <h3>亲情代办与驿站兑换</h3>
              <p>支持子女兼任志愿者复合身份，远程代父母下单、实时转赠时间币并核销社区物资。</p>
            </div>
          </div>

          <div class="finale-actions">
            <button type="button" class="finale-primary-btn" @click="openQuickDialog">
              一键选择角色登录
            </button>
            <button type="button" class="finale-secondary-btn" @click="$router.push('/login')">
              前往账号登录页
            </button>
          </div>
        </div>
      </section>
    </div>

    <!-- Scroll height track driving p in [0, 1] -->
    <div id="top" class="scroll-spacer" aria-hidden="true"></div>

    <!-- Native <dialog> Quick Role Sign-in Modal -->
    <dialog ref="dialogRef" class="quick-dialog" @click.self="closeQuickDialog">
      <div class="dialog-sheet">
        <div class="dialog-head">
          <h3>选择演示身份进入系统</h3>
          <button type="button" class="dialog-close" aria-label="关闭" @click="closeQuickDialog">×</button>
        </div>
        <p class="dialog-sub">所有演示账号均已预置真实社区档案、工单与时间银行账务数据，默认密码 123456。</p>

        <div class="quick-role-list">
          <button
            v-for="r in quickRoles"
            :key="r.username"
            type="button"
            class="quick-role-row"
            :disabled="loggingInRole !== ''"
            @click="enterQuickRole(r.username)"
          >
            <div>
              <strong>{{ r.label }}</strong>
              <span>{{ r.desc }}</span>
            </div>
            <span class="role-go">{{ loggingInRole === r.username ? '登录中...' : '进入' }}</span>
          </button>
        </div>
      </div>
    </dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'

const router = useRouter()
const auth = useAuthStore()
const care = useElderCareStore()

const progress = ref(0)
const pointerX = ref(0)
const pointerY = ref(0)
const reducedMotion = ref(false)
const finaleTab = ref<'admin' | 'mobile'>('admin')
const dialogRef = ref<HTMLDialogElement | null>(null)
const loggingInRole = ref('')

const quickRoles = [
  { username: 'admin', label: '居委会管理员', desc: '老龄态势大屏、智能推荐派单、异常复核与明文审计' },
  { username: 'grid01', label: '社区第一网格员', desc: '本网格明文可见、跨网格自动脱敏、无手机老人代理建档' },
  { username: 'elder01', label: '长辈关怀模式老人', desc: '自动开启高对比大字界面，首页两步极速预约上门服务' },
  { username: 'vol01', label: '五星社区志愿者', desc: '公海任务池抢单、围栏打卡签入、水印拍照签出与物资兑换' },
  { username: 'zhang_family', label: '子女与志愿者复合身份', desc: '代绑定父母下单、志愿接单赚币与亲情代际转赠' }
]

const clamp = (v: number, lo = 0, hi = 1) => Math.min(hi, Math.max(lo, v))
const invLerp = (a: number, b: number, v: number) => clamp((v - a) / (b - a))
const smooth = (t: number) => t * t * (3 - 2 * t)

const headerVisible = computed(() => progress.value > 0.045)
const onDarkScene = computed(() => progress.value > 0.72)

// Scene 0 (Cover: p 0.00 -> 0.42)
const coverSectionStyle = computed(() => {
  const hidden = progress.value > 0.44
  return {
    visibility: (hidden ? 'hidden' : 'visible') as 'hidden' | 'visible',
    pointerEvents: (progress.value > 0.32 ? 'none' : 'auto') as 'none' | 'auto'
  }
})

const coverSceneStyle = computed(() => {
  const t = invLerp(0, 0.42, progress.value)
  const scale = reducedMotion.value ? 1.04 : 1.04 + t * 0.12
  const ty = reducedMotion.value ? 0 : t * -3.5
  const px = reducedMotion.value ? 0 : pointerX.value * -8
  const py = reducedMotion.value ? 0 : pointerY.value * -5
  return {
    transform: `translate3d(${px}px, calc(${ty}% + ${py}px), 0) scale(${scale})`
  }
})

const coverTitleStyle = computed(() => {
  const t = smooth(invLerp(0.02, 0.28, progress.value))
  const opacity = 1 - t
  const ty = reducedMotion.value ? 0 : t * -42
  const scale = reducedMotion.value ? 1 : 1 - t * 0.05
  return {
    opacity,
    transform: `translate3d(0, ${ty}px, 0) scale(${scale})`
  }
})

const coverNearStyle = computed(() => {
  const t = smooth(invLerp(0, 0.36, progress.value))
  // Outward tuck & scale forward so foreground pine clears 100% of viewport
  const scale = reducedMotion.value ? 1.04 : 1.04 + t * 0.48
  const ty = reducedMotion.value ? 0 : t * 26
  const opacity = 1 - smooth(invLerp(0.24, 0.38, progress.value))
  const px = reducedMotion.value ? 0 : pointerX.value * 22
  const py = reducedMotion.value ? 0 : pointerY.value * 12
  return {
    opacity,
    transform: `translate3d(${px}px, calc(${ty}% + ${py}px), 0) scale(${scale})`
  }
})

// Scene 1 (Time Bank Story: p 0.30 -> 0.78)
const storySectionStyle = computed(() => {
  const p = progress.value
  const visible = p >= 0.28 && p <= 0.80
  const wipeIn = smooth(invLerp(0.30, 0.42, p))
  const insetLeft = (1 - wipeIn) * 100
  return {
    visibility: (visible ? 'visible' : 'hidden') as 'visible' | 'hidden',
    clipPath: `inset(0 0 0 ${insetLeft}%)`,
    pointerEvents: (p >= 0.40 && p <= 0.70 ? 'auto' : 'none') as 'auto' | 'none'
  }
})

const storySceneStyle = computed(() => {
  const t = invLerp(0.30, 0.78, progress.value)
  const scale = reducedMotion.value ? 1.06 : 1.08 - t * 0.05
  const tx = reducedMotion.value ? 0 : (0.5 - t) * 2.5
  const px = reducedMotion.value ? 0 : pointerX.value * -6
  return {
    transform: `translate3d(calc(${tx}% + ${px}px), 0, 0) scale(${scale})`
  }
})

const storyCopyStyle = computed(() => {
  const enter = smooth(invLerp(0.36, 0.46, progress.value))
  const exit = smooth(invLerp(0.66, 0.74, progress.value))
  const opacity = enter * (1 - exit)
  const ty = reducedMotion.value ? 0 : (1 - enter) * 24 - exit * 20
  return {
    opacity,
    transform: `translate3d(0, ${ty}px, 0)`
  }
})

// Scene 2 (Architectural Finale: p 0.66 -> 1.00)
const finaleSectionStyle = computed(() => {
  const p = progress.value
  const visible = p >= 0.64
  const wipeIn = smooth(invLerp(0.66, 0.78, p))
  const insetTop = (1 - wipeIn) * 100
  return {
    visibility: (visible ? 'visible' : 'hidden') as 'visible' | 'hidden',
    clipPath: `inset(${insetTop}% 0 0 0)`,
    pointerEvents: (p >= 0.74 ? 'auto' : 'none') as 'auto' | 'none'
  }
})

const finaleBgStyle = computed(() => {
  const t = invLerp(0.66, 1, progress.value)
  const scale = reducedMotion.value ? 1.04 : 1.12 - t * 0.06
  return {
    transform: `scale(${scale})`
  }
})

const finaleContentStyle = computed(() => {
  const enter = smooth(invLerp(0.74, 0.85, progress.value))
  const ty = reducedMotion.value ? 0 : (1 - enter) * 24
  return {
    opacity: enter,
    transform: `translate3d(0, ${ty}px, 0)`
  }
})

let rafId = 0
let targetProgress = 0
let isScreenshotMode = false

function updateScroll() {
  const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight)
  targetProgress = clamp(window.scrollY / maxScroll)
  if (isScreenshotMode || reducedMotion.value) {
    progress.value = targetProgress
  }
}

function tick() {
  if (!isScreenshotMode && !reducedMotion.value) {
    progress.value += (targetProgress - progress.value) * 0.14
    if (Math.abs(targetProgress - progress.value) < 0.0004) {
      progress.value = targetProgress
    }
  }
  rafId = requestAnimationFrame(tick)
}

function onPointerMove(e: PointerEvent) {
  if (e.pointerType !== 'mouse' || reducedMotion.value) return
  pointerX.value = (e.clientX / window.innerWidth - 0.5) * 2
  pointerY.value = (e.clientY / window.innerHeight - 0.5) * 2
}

function scrollToProgress(p: number) {
  const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight)
  window.scrollTo({ top: maxScroll * p, behavior: reducedMotion.value ? 'auto' : 'smooth' })
}

function goWorkspaceOrLogin() {
  if (auth.isLoggedIn) {
    router.push(auth.canAccessAdmin ? '/admin/dashboard' : '/m/home')
  } else {
    router.push('/login')
  }
}

function openQuickDialog() {
  dialogRef.value?.showModal()
}

function closeQuickDialog() {
  dialogRef.value?.close()
}

async function enterQuickRole(username: string) {
  loggingInRole.value = username
  try {
    const res: any = await authApi.login({ username, password: '123456' })
    const { accessToken, user } = res.data
    auth.setSession(accessToken, user)
    care.setEnabled(!!user.elderCareMode, false)
    closeQuickDialog()
    ElMessage.success(`已进入系统，当前身份：${user.realName}`)
    router.push(auth.canAccessAdmin ? '/admin/dashboard' : '/m/home')
  } finally {
    loggingInRole.value = ''
  }
}

onMounted(() => {
  const params = new URLSearchParams(window.location.search)
  const mq = window.matchMedia('(prefers-reduced-motion: reduce)')
  reducedMotion.value = mq.matches || params.get('reducedMotion') === '1'
  isScreenshotMode = params.get('screenshot') === '1'

  const forcedP = params.get('p')
  if (forcedP !== null && !Number.isNaN(Number(forcedP))) {
    const p = clamp(Number(forcedP))
    targetProgress = p
    progress.value = p
    requestAnimationFrame(() => {
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight)
      window.scrollTo(0, maxScroll * p)
    })
  } else {
    updateScroll()
  }

  window.addEventListener('scroll', updateScroll, { passive: true })
  window.addEventListener('pointermove', onPointerMove, { passive: true })
  rafId = requestAnimationFrame(tick)

  if (isScreenshotMode) {
    requestAnimationFrame(() => {
      requestAnimationFrame(() => {
        document.body.id = 'screenshot-ready'
      })
    })
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', updateScroll)
  window.removeEventListener('pointermove', onPointerMove)
  cancelAnimationFrame(rafId)
})
</script>

<style scoped>
.portal-root {
  position: relative;
  width: 100%;
  background: #0a1312;
  color: var(--ink-primary);
}

.scroll-spacer {
  height: 440vh;
  width: 100%;
}

.stage-fixed {
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100dvh;
  overflow: hidden;
  z-index: 1;
}

/* Minimal Bar-Free Corner Header (hidden at p = 0) */
.corner-header {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 40;
  padding: 24px 36px 0;
  display: flex;
  justify-content: space-between;
  align-items: center;
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
  transition: opacity 220ms var(--ease-out), visibility 220ms var(--ease-out), color 220ms var(--ease-out);
}

.corner-header.is-visible {
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
}

.wordmark {
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #0f172a;
  text-decoration: none;
}

.corner-header.is-dark .wordmark {
  color: #f4f7f6;
}

.corner-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cta-ghost {
  appearance: none;
  border: 1px solid rgba(15, 23, 42, 0.22);
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(10px);
  color: #0f172a;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  padding: 9px 16px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 180ms var(--ease-out), border-color 180ms var(--ease-out);
}

.cta-ghost:hover {
  background: #ffffff;
  border-color: rgba(15, 23, 42, 0.4);
}

.corner-header.is-dark .cta-ghost {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(244, 247, 246, 0.28);
  color: #f4f7f6;
}

.corner-header.is-dark .cta-ghost:hover {
  background: rgba(255, 255, 255, 0.16);
}

.cta-solid {
  appearance: none;
  border: 1px solid #0c5a46;
  background: #0c5a46;
  color: #f8fafc;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  padding: 9px 18px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 180ms var(--ease-out), transform 180ms var(--ease-out);
}

.cta-solid:hover {
  background: #084334;
}

.corner-header.is-dark .cta-solid {
  background: #f4f7f6;
  border-color: #f4f7f6;
  color: #0a1312;
}

.corner-header.is-dark .cta-solid:hover {
  background: #e2e8f0;
}

/* Shared Scene Layer & Overscan Container */
.scene-layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  overflow: hidden;
}

.scene-cover {
  z-index: 10;
  background: #d8e2ec;
}

.scene-story {
  z-index: 20;
  background: #eceae4;
}

.scene-finale {
  z-index: 30;
  background: #0a1312;
}

.overscan-frame {
  position: relative;
  width: 100%;
  height: 100%;
}

.plane-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  user-select: none;
  will-change: transform;
}

.plane-scene {
  z-index: 1;
}

.plane-near {
  z-index: 4;
  object-position: center bottom;
  pointer-events: none;
}

/* Scene 0: Z-Sandwiched Monumental Cover Title (z-index 3, behind z-near 4) */
.cover-title-layer {
  position: absolute;
  z-index: 3;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  padding-top: clamp(3.6rem, 10dvh, 7.5rem);
  padding-inline: 24px;
  text-align: center;
  will-change: transform, opacity;
}

.cover-display {
  margin: 0;
  font-size: clamp(4.6rem, min(13vw, 22dvh), 11.5rem);
  font-weight: 900;
  line-height: 0.94;
  letter-spacing: -0.045em;
  color: #0c1724;
}

.cover-sub {
  margin: clamp(12px, 2dvh, 22px) 0 0;
  font-size: clamp(16px, min(1.8vw, 2.6dvh), 22px);
  font-weight: 500;
  color: #1e293b;
  letter-spacing: 0.04em;
  max-width: 34ch;
}

.cover-cta-row {
  margin-top: clamp(18px, 3dvh, 30px);
  position: relative;
  z-index: 6;
}

.cover-primary-btn {
  appearance: none;
  border: none;
  background: #0c5a46;
  color: #f8fafc;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  padding: 13px 30px;
  border-radius: 999px;
  cursor: pointer;
  box-shadow: 0 10px 28px rgba(12, 90, 70, 0.24);
  transition: background-color 180ms var(--ease-out), transform 180ms var(--ease-out);
}

.cover-primary-btn:hover {
  background: #084334;
  transform: translateY(-1px);
}

/* Scene 1: Copy Pocket over Right Sunlit Wall */
.story-copy-pocket {
  position: absolute;
  z-index: 5;
  top: 50%;
  right: clamp(28px, 6vw, 88px);
  width: min(44vw, 560px);
  transform: translateY(-50%);
  padding: 20px 0;
  color: #0f172a;
}

.story-heading {
  margin: 0;
  font-size: clamp(28px, min(3.4vw, 5.2dvh), 46px);
  font-weight: 800;
  line-height: 1.15;
  letter-spacing: -0.03em;
  color: #0f172a;
}

.story-body {
  margin: 18px 0 0;
  font-size: clamp(14.5px, 1.15vw, 16px);
  line-height: 1.75;
  color: #273449;
  max-width: 46ch;
}

.story-facts {
  margin-top: 32px;
  padding-top: 22px;
  border-top: 1px solid rgba(15, 23, 42, 0.16);
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.fact-col {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.fact-col strong {
  font-size: 15px;
  font-weight: 700;
  color: #0c5a46;
}

.fact-col span {
  font-size: 13px;
  line-height: 1.5;
  color: #475569;
}

/* Scene 2: Architectural Finale */
.finale-ambient-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.2;
  filter: saturate(0.55) contrast(1.08);
  pointer-events: none;
}

.finale-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(10, 19, 18, 0.92) 0%, rgba(10, 19, 18, 0.78) 55%, rgba(10, 19, 18, 0.94) 100%);
  pointer-events: none;
}

.finale-inner {
  position: relative;
  z-index: 4;
  height: 100%;
  max-width: 1040px;
  margin: 0 auto;
  padding: clamp(72px, 11dvh, 110px) 32px 40px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  color: #f4f7f6;
}

.finale-heading {
  margin: 0;
  font-size: clamp(30px, min(4vw, 6dvh), 54px);
  font-weight: 800;
  line-height: 1.12;
  letter-spacing: -0.03em;
  color: #f4f7f6;
}

.finale-sub {
  margin: 14px 0 0;
  font-size: clamp(14.5px, 1.25vw, 17px);
  line-height: 1.65;
  color: #b7c4c1;
  max-width: 56ch;
}

.finale-switcher {
  margin-top: clamp(22px, 3.5dvh, 36px);
  display: inline-flex;
  align-self: flex-start;
  padding: 4px;
  border-radius: 999px;
  background: rgba(244, 247, 246, 0.08);
  border: 1px solid rgba(244, 247, 246, 0.14);
}

.finale-switcher button {
  appearance: none;
  border: none;
  background: transparent;
  color: #b7c4c1;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  padding: 8px 18px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 180ms var(--ease-out), color 180ms var(--ease-out);
}

.finale-switcher button.active {
  background: #f4f7f6;
  color: #0a1312;
}

.finale-grid {
  margin-top: clamp(20px, 3dvh, 32px);
  padding-top: 24px;
  border-top: 1px solid rgba(244, 247, 246, 0.14);
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 28px;
}

.finale-item h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  color: #f4f7f6;
}

.finale-item p {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.65;
  color: #b7c4c1;
}

.finale-actions {
  margin-top: clamp(24px, 4dvh, 42px);
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.finale-primary-btn {
  appearance: none;
  border: none;
  background: #2bb58d;
  color: #061410;
  font-family: inherit;
  font-size: 15px;
  font-weight: 700;
  padding: 13px 28px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 180ms var(--ease-out), transform 180ms var(--ease-out);
}

.finale-primary-btn:hover {
  background: #39c99f;
  transform: translateY(-1px);
}

.finale-secondary-btn {
  appearance: none;
  border: 1px solid rgba(244, 247, 246, 0.28);
  background: transparent;
  color: #f4f7f6;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  padding: 12px 24px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 180ms var(--ease-out), border-color 180ms var(--ease-out);
}

.finale-secondary-btn:hover {
  background: rgba(244, 247, 246, 0.1);
  border-color: rgba(244, 247, 246, 0.5);
}

/* Native Quick Role <dialog> */
.quick-dialog {
  border: none;
  padding: 0;
  background: transparent;
  max-width: 520px;
  width: calc(100% - 32px);
}

.quick-dialog::backdrop {
  background: rgba(10, 19, 18, 0.58);
  backdrop-filter: blur(6px);
}

.dialog-sheet {
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 24px;
  color: var(--ink-primary);
}

.dialog-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.dialog-head h3 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.dialog-close {
  appearance: none;
  border: none;
  background: transparent;
  font-size: 24px;
  line-height: 1;
  color: var(--ink-muted);
  cursor: pointer;
  padding: 4px 8px;
}

.dialog-sub {
  margin: 8px 0 18px;
  font-size: 13.5px;
  color: var(--ink-secondary);
}

.quick-role-list {
  display: flex;
  flex-direction: column;
  border-top: 1px solid var(--line);
}

.quick-role-row {
  appearance: none;
  border: none;
  border-bottom: 1px solid var(--line);
  background: transparent;
  padding: 14px 4px;
  text-align: left;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  cursor: pointer;
  font-family: inherit;
  transition: background-color 150ms var(--ease-out), padding-left 150ms var(--ease-out);
}

.quick-role-row:hover {
  background: var(--bg-page);
  padding-left: 10px;
}

.quick-role-row strong {
  display: block;
  font-size: 15px;
  color: var(--ink-primary);
}

.quick-role-row span {
  display: block;
  font-size: 13px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.role-go {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--accent) !important;
  flex-shrink: 0;
}

@media (max-width: 900px) {
  .corner-header {
    padding: 16px 18px 0;
  }
  .cta-ghost {
    display: none;
  }
  .story-copy-pocket {
    top: auto;
    bottom: 24px;
    right: 16px;
    left: 16px;
    width: auto;
    transform: none;
    background: rgba(255, 255, 255, 0.92);
    backdrop-filter: blur(12px);
    border-radius: 14px;
    padding: 20px;
  }
  .story-facts {
    grid-template-columns: 1fr;
    gap: 12px;
    margin-top: 18px;
    padding-top: 14px;
  }
  .finale-inner {
    padding: 76px 20px 28px;
    justify-content: flex-start;
    overflow-y: auto;
  }
  .finale-grid {
    grid-template-columns: 1fr;
    gap: 16px;
  }
}
</style>
