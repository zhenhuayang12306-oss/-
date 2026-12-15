// 极简建筑线性图标元数据：克制单色调，避免彩虹糖果块与 Emoji 杂音

export interface ServiceVisual {
  accent: string
  tint: string
  tag: string
  svg: string
}

const SERVICE_MAP: Record<string, ServiceVisual> = {
  MEAL: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '营养配餐准时送达',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M4 12h16a8 8 0 0 1-16 0Z"/><path d="M7 19h10"/><path d="M9.5 5.5c0 1.4.8 1.9.8 2.8"/><path d="M14.5 4.5c0 1.4.8 1.9.8 2.8"/></svg>'
  },
  MEDICAL: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '专人陪诊安心护送',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><rect x="3.5" y="5.5" width="17" height="14" rx="3"/><path d="M8.5 5.5V4a1.5 1.5 0 0 1 1.5-1.5h4A1.5 1.5 0 0 1 15.5 4v1.5"/><path d="M12 9.5v6"/><path d="M9 12.5h6"/></svg>'
  },
  CLEANING: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '居家保洁窗明几净',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l1.5 4.5L18 9l-4.5 1.5L12 15l-1.5-4.5L6 9l4.5-1.5L12 3z"/><path d="M19 15l.7 2.1L21.8 17.8l-2.1.7-.7 2.1-.7-2.1-2.1-.7 2.1-.7.7-2.1z"/></svg>'
  },
  SHOPPING: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '买菜代药近邻跑腿',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M6 7.5h12l-1 12.5H7L6 7.5Z"/><path d="M9 7.5V6a3 3 0 0 1 6 0v1.5"/></svg>'
  },
  REPAIR: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '水电排查上门检修',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14.7 6.3a4 4 0 0 0-5.4 5.4l-5.3 5.3a1.5 1.5 0 0 0 2.1 2.1l5.3-5.3a4 4 0 0 0 5.4-5.4l-2.2 2.2-2.1-2.1 2.2-2.2Z"/></svg>'
  },
  COMPANION: {
    accent: '#0C5A46',
    tint: '#EAF4F1',
    tag: '暖心聊天情绪关怀',
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M20.5 11.5a8.5 8.5 0 0 1-8.5 8.5c-1.4 0-2.7-.3-3.9-.9L3.5 20.5l1.7-4.8A8.5 8.5 0 1 1 20.5 11.5Z"/></svg>'
  }
}

export function getServiceVisual(codeOrName?: string): ServiceVisual {
  const key = String(codeOrName || '').toUpperCase()
  if (key.includes('MEAL') || key.includes('助餐')) return SERVICE_MAP.MEAL
  if (key.includes('MED') || key.includes('助医')) return SERVICE_MAP.MEDICAL
  if (key.includes('CLEAN') || key.includes('助洁')) return SERVICE_MAP.CLEANING
  if (key.includes('SHOP') || key.includes('代购')) return SERVICE_MAP.SHOPPING
  if (key.includes('REPAIR') || key.includes('维修')) return SERVICE_MAP.REPAIR
  return SERVICE_MAP.COMPANION
}

export function getMallVisual(category?: string): { svg: string } {
  const c = String(category || '')
  if (c.includes('粮油') || c.includes('米')) {
    return {
      svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M6 8h12l-1 11.5a1.5 1.5 0 0 1-1.5 1.5h-7A1.5 1.5 0 0 1 7 19.5L6 8Z"/><path d="M8.5 8V6a3.5 3.5 0 0 1 7 0v2"/></svg>'
    }
  }
  if (c.includes('健康') || c.includes('器材')) {
    return {
      svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20s-6.5-4.3-8.5-8.5C2 8.3 3.9 5 7 5c1.9 0 3.3 1 5 2.7C13.7 6 15.1 5 17 5c3.1 0 5 3.3 3.5 6.5C18.5 15.7 12 20 12 20Z"/><path d="M9.5 12h5"/><path d="M12 9.5v5"/></svg>'
    }
  }
  return {
    svg: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><rect x="3.5" y="6.5" width="17" height="11" rx="2"/><path d="M15.5 6.5v11"/><path d="M7.5 12h4.5"/></svg>'
  }
}

export function timeGreeting(): string {
  const h = new Date().getHours()
  if (h < 11) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
}
