<template>
  <div
    ref="canvasRef"
    class="login-canvas"
    @mousemove="onPointerMove"
    @mouseleave="onPointerLeave"
  >
    <!-- Plane 1: z-scene 阳光康养庭院 -->
    <img ref="bgRef" src="/assets/portal/scene-cover.jpg" alt="" aria-hidden="true" class="backdrop-img" />
    <div class="backdrop-veil"></div>
    <!-- Plane 3: z-near 原生 RGBA 透明松枝前景（反向鼠标景深视差） -->
    <img ref="fgRef" src="/assets/portal/layer-cover-fg.png" alt="" aria-hidden="true" class="backdrop-fg" />

    <!-- Single-line borderless top bar -->
    <header class="login-nav">
      <router-link to="/" class="nav-wordmark">时邻</router-link>
      <router-link to="/" class="nav-link">返回展示门户</router-link>
    </header>

    <!-- Asymmetric architectural layout: headline on open sky left, clean sign-in sheet right -->
    <main class="login-stage">
      <section class="login-editorial">
        <h1>社区居家养老<br />与时间银行平台</h1>
        <p>面向居委会、社区网格员、志愿者与居家老人家庭的一体化协同入口。</p>
      </section>

      <section class="signin-sheet" aria-label="账号登录">
        <h2 class="sheet-title">登录账号</h2>

        <el-form :model="form" label-position="top" class="signin-form" @submit.prevent="handleLogin">
          <el-form-item label="账号或手机号">
            <el-input v-model="form.username" size="large" placeholder="请输入账号或手机号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="演示账号默认密码 123456"
            />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="handleLogin">
            进入系统
          </el-button>
        </el-form>

        <!-- Clean hairline quick-role switcher (no nested cards or decorative pills) -->
        <div class="quick-block">
          <div class="quick-head">
            <span>演示角色快捷填充</span>
            <span class="quick-pw">密码 123456</span>
          </div>
          <div class="role-list" role="radiogroup" aria-label="演示角色选择">
            <button
              v-for="r in demoRoles"
              :key="r.username"
              type="button"
              role="radio"
              :aria-checked="form.username === r.username"
              class="role-row"
              :class="{ active: form.username === r.username }"
              @click="fill(r.username)"
            >
              <span class="role-name">{{ r.label }}</span>
              <span class="role-desc">{{ r.desc }}</span>
            </button>
          </div>
        </div>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import gsap from 'gsap'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useElderCareStore } from '@/stores/elderCare'
import { defaultHomeForAuth } from '@/router'

const router = useRouter()
const auth = useAuthStore()
const care = useElderCareStore()

const loading = ref(false)
const form = reactive({ username: 'admin', password: '123456' })

const canvasRef = ref<HTMLElement | null>(null)
const bgRef = ref<HTMLElement | null>(null)
const fgRef = ref<HTMLElement | null>(null)
const prefersReduced =
  typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches

let bgX: ((v: number) => gsap.core.Tween) | null = null
let bgY: ((v: number) => gsap.core.Tween) | null = null
let fgX: ((v: number) => gsap.core.Tween) | null = null
let fgY: ((v: number) => gsap.core.Tween) | null = null
let fgIdleTween: gsap.core.Tween | null = null

function onPointerMove(e: MouseEvent) {
  if (prefersReduced || !canvasRef.value) return
  const r = canvasRef.value.getBoundingClientRect()
  const nx = ((e.clientX - r.left) / Math.max(1, r.width) - 0.5) * 2
  const ny = ((e.clientY - r.top) / Math.max(1, r.height) - 0.5) * 2
  bgX?.(-nx * 14)
  bgY?.(-ny * 9)
  fgX?.(nx * 34)
  fgY?.(ny * 18)
}

function onPointerLeave() {
  if (prefersReduced) return
  bgX?.(0)
  bgY?.(0)
  fgX?.(0)
  fgY?.(0)
}

onMounted(() => {
  if (prefersReduced) return
  if (bgRef.value) {
    gsap.set(bgRef.value, { scale: 1.09 })
    bgX = gsap.quickTo(bgRef.value, 'x', { duration: 0.75, ease: 'power3.out' })
    bgY = gsap.quickTo(bgRef.value, 'y', { duration: 0.75, ease: 'power3.out' })
  }
  if (fgRef.value) {
    gsap.set(fgRef.value, { scale: 1.06 })
    fgX = gsap.quickTo(fgRef.value, 'x', { duration: 0.55, ease: 'power3.out' })
    fgY = gsap.quickTo(fgRef.value, 'y', { duration: 0.55, ease: 'power3.out' })
    fgIdleTween = gsap.to(fgRef.value, {
      rotation: 0.65,
      duration: 4.5,
      repeat: -1,
      yoyo: true,
      ease: 'sine.inOut',
      transformOrigin: '50% 100%'
    })
  }
})

onBeforeUnmount(() => {
  fgIdleTween?.kill()
})

const demoRoles = [
  { username: 'admin', label: '居委会管理员', desc: '全社区态势大屏、异常终审与规则' },
  { username: 'grid01', label: '第一网格员', desc: '本网格一线工作台、代建档与核实' },
  { username: 'elder01', label: '长辈关怀模式', desc: '大字适老两步下单' },
  { username: 'vol01', label: '五星志愿者', desc: '任务抢单与水印打卡' },
  { username: 'zhang_family', label: '子女兼志愿者', desc: '代父母下单与亲情转赠' }
]

function fill(username: string) {
  form.username = username
  form.password = '123456'
}

async function handleLogin() {
  loading.value = true
  try {
    const res: any = await authApi.login(form)
    const { accessToken, user } = res.data
    auth.setSession(accessToken, user)
    care.setEnabled(!!user.elderCareMode, false)
    ElMessage.success(`欢迎回来，${user.realName}`)
    router.push(defaultHomeForAuth(auth))
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-canvas {
  position: relative;
  min-height: 100dvh;
  width: 100%;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: #dce5ef;
}

.backdrop-img {
  position: absolute;
  inset: -4%;
  width: 108%;
  height: 108%;
  object-fit: cover;
  object-position: center 62%;
  pointer-events: none;
  will-change: transform;
  z-index: 1;
}

.backdrop-veil {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: linear-gradient(
    95deg,
    rgba(13, 30, 66, 0.76) 0%,
    rgba(18, 43, 94, 0.52) 52%,
    rgba(15, 23, 42, 0.28) 100%
  );
  pointer-events: none;
}

.backdrop-fg {
  position: absolute;
  inset: -5%;
  width: 110%;
  height: 110%;
  object-fit: cover;
  object-position: center bottom;
  z-index: 3;
  opacity: 0.88;
  pointer-events: none;
  will-change: transform;
}

.login-nav {
  position: relative;
  z-index: 10;
  padding: 24px 40px 0;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.nav-wordmark {
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #ffffff;
  text-decoration: none;
}

.nav-link {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
  text-decoration: none;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(8px);
  transition: background-color 160ms var(--ease-out);
}

.nav-link:hover {
  background: #ffffff;
}

.login-stage {
  position: relative;
  z-index: 10;
  flex: 1;
  max-width: 1180px;
  width: 100%;
  margin: 0 auto;
  padding: 24px 40px 44px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 432px;
  align-items: center;
  gap: 56px;
}

.login-editorial {
  align-self: start;
  padding-top: clamp(24px, 8dvh, 72px);
}

.login-editorial h1 {
  margin: 0;
  font-size: clamp(36px, 4.4vw, 54px);
  font-weight: 800;
  line-height: 1.16;
  letter-spacing: -0.03em;
  color: #ffffff;
}

.login-editorial p {
  margin: 16px 0 0;
  font-size: 16px;
  line-height: 1.65;
  color: #e2e8f0;
  max-width: 34ch;
}

.signin-sheet {
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(18px);
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 18px;
  padding: 32px 30px 26px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.14);
}

.sheet-title {
  margin: 0 0 20px;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
}

.signin-form :deep(.el-form-item__label) {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink-secondary);
  padding-bottom: 6px;
}

.submit-btn {
  width: 100%;
  height: 46px;
  font-size: 15px;
  font-weight: 600;
  border-radius: 10px;
  margin-top: 4px;
}

.quick-block {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}

.quick-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.quick-pw {
  font-weight: 500;
  color: var(--ink-muted);
}

.role-list {
  display: flex;
  flex-direction: column;
  border-top: 1px solid #edf0f4;
}

.role-row {
  appearance: none;
  border: none;
  border-bottom: 1px solid #edf0f4;
  background: transparent;
  padding: 10px 8px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: background-color 150ms var(--ease-out), color 150ms var(--ease-out);
}

.role-row:hover {
  background: #f5f7fa;
}

.role-row.active {
  background: var(--accent-soft);
}

.role-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
  white-space: nowrap;
}

.role-row.active .role-name {
  color: var(--accent);
}

.role-desc {
  font-size: 13px;
  color: var(--ink-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 920px) {
  .login-nav {
    padding: 18px 20px 0;
  }
  .login-stage {
    grid-template-columns: 1fr;
    gap: 20px;
    padding: 18px 18px 32px;
    align-content: center;
  }
  .login-editorial {
    padding-top: 4px;
  }
  .login-editorial h1 {
    font-size: 30px;
  }
  .login-editorial p {
    display: none;
  }
  .signin-sheet {
    padding: 24px 20px;
  }
}
</style>
