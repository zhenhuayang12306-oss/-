import { ref } from 'vue'
import gsap from 'gsap'

const STORAGE_KEY = 'ec_motion_enabled'

const prefersReduced =
  typeof window !== 'undefined' &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches

function readInitialMotion(): boolean {
  if (prefersReduced) return false
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved === '0') return false
    if (saved === '1') return true
  } catch {}
  return true
}

const motionEnabled = ref<boolean>(readInitialMotion())

export function useMotionPreference() {
  function setMotion(val: boolean) {
    motionEnabled.value = val
    try {
      localStorage.setItem(STORAGE_KEY, val ? '1' : '0')
    } catch {}
  }

  function toggleMotion() {
    setMotion(!motionEnabled.value)
  }

  function isElderCareActive(): boolean {
    if (typeof document === 'undefined') return false
    return document.documentElement.getAttribute('data-theme') === 'elder-care'
  }

  /**
   * 卡片/列表错峰浮现（长辈关怀模式自动降级为无弹跳柔和淡入，防眩晕）
   */
  function staggerReveal(
    root: HTMLElement | null | undefined,
    selector: string,
    opts?: { y?: number; duration?: number; stagger?: number }
  ) {
    if (!root || !motionEnabled.value) return
    const nodes = root.querySelectorAll(selector)
    if (!nodes.length) return
    const gentle = isElderCareActive()
    gsap.fromTo(
      nodes,
      { opacity: 0, y: gentle ? 6 : (opts?.y ?? 14), scale: gentle ? 1 : 0.985 },
      {
        opacity: 1,
        y: 0,
        scale: 1,
        duration: gentle ? 0.28 : (opts?.duration ?? 0.48),
        stagger: gentle ? 0.025 : (opts?.stagger ?? 0.045),
        ease: gentle ? 'power1.out' : 'back.out(1.15)',
        clearProps: 'transform,opacity',
        overwrite: 'auto'
      }
    )
  }

  /**
   * 数值平滑滚动计数（核心 KPI / 存折余额 / 综合得分）
   */
  function tweenNumbers<T extends Record<string, number>>(
    stateObj: T,
    targets: Partial<T>,
    duration = 0.72
  ) {
    if (!motionEnabled.value || isElderCareActive()) {
      Object.assign(stateObj, targets)
      return
    }
    const snap: Record<string, number> = {}
    Object.keys(targets).forEach((k) => {
      snap[k] = 1
    })
    gsap.to(stateObj, {
      ...targets,
      duration,
      ease: 'power2.out',
      snap,
      overwrite: 'auto'
    })
  }

  /**
   * 流体横向进度条/得分尺错峰推进（仅用 transform: scaleX，绝不触发重排；动效关闭时直接落位真实比例）
   */
  function animateBars(root: HTMLElement | null | undefined, selector = '.gsap-meter') {
    if (!root) return
    const bars = root.querySelectorAll<HTMLElement>(selector)
    if (!bars.length) return
    if (!motionEnabled.value) {
      bars.forEach((bar) => {
        const ratio = Math.max(0.04, Math.min(1, Number(bar.dataset.ratio ?? 1)))
        bar.style.transformOrigin = 'left center'
        bar.style.transform = `scaleX(${ratio})`
      })
      return
    }
    const gentle = isElderCareActive()
    bars.forEach((bar, idx) => {
      const ratio = Number(bar.dataset.ratio ?? 1)
      gsap.fromTo(
        bar,
        { scaleX: 0, transformOrigin: 'left center' },
        {
          scaleX: Math.max(0.04, Math.min(1, ratio)),
          duration: gentle ? 0.25 : 0.56,
          delay: gentle ? 0 : idx * 0.045,
          ease: 'power2.out',
          overwrite: 'auto'
        }
      )
    })
  }

  /**
   * 触控/点击轻度弹性回弹（长辈模式跳过缩放仅保留色变）
   */
  function springTap(el: HTMLElement | null | undefined) {
    if (!el || !motionEnabled.value || isElderCareActive()) return
    gsap.fromTo(
      el,
      { scale: 0.96 },
      { scale: 1, duration: 0.34, ease: 'elastic.out(1, 0.55)', clearProps: 'transform' }
    )
  }

  return {
    motionEnabled,
    setMotion,
    toggleMotion,
    staggerReveal,
    tweenNumbers,
    animateBars,
    springTap
  }
}
