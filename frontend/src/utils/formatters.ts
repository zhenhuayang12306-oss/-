// 全端统一中文语义字典与时间格式化工具（彻底消除前端界面中的原始英文枚举与 ISO 'T' 格式）

export function formatDateTime(val?: string | null): string {
  if (!val) return '-'
  return String(val).replace('T', ' ').slice(0, 16)
}

export function orderStatusLabel(status?: string): string {
  const map: Record<string, string> = {
    PENDING: '待接单',
    ACCEPTED: '已接单',
    IN_SERVICE: '服务中',
    WAIT_EVALUATE: '待评价',
    REVIEW_REQUIRED: '异常待复核',
    COMPLETED: '已完成',
    CANCELLED: '已取消',
    REJECTED: '复核驳回'
  }
  return (status && map[status]) || status || '-'
}

export function orderChannelLabel(channel?: string): string {
  const map: Record<string, string> = {
    ELDER_SELF: '老人自主',
    FAMILY_PROXY: '子女代办',
    GRID_PROXY: '网格员代办'
  }
  return (channel && map[channel]) || channel || '-'
}

export function roleLabel(role?: string): string {
  const map: Record<string, string> = {
    ROLE_ADMIN: '居委会管理员',
    ROLE_GRID_WORKER: '社区网格员',
    ROLE_VOLUNTEER: '志愿者',
    ROLE_FAMILY: '子女/家属',
    ROLE_ELDER: '老人'
  }
  return (role && map[role]) || role || '-'
}

export function assetTypeLabel(asset?: string): string {
  const map: Record<string, string> = {
    TIME_COIN: '时间币',
    SUBSIDY: '公益补贴',
    VOLUNTEER_HOURS: '荣誉工时'
  }
  return (asset && map[asset]) || asset || '-'
}

export function bizTypeLabel(biz?: string): string {
  const map: Record<string, string> = {
    SUBSIDY_GRANT: '补贴发放',
    SUBSIDY_RESET: '月度补贴',
    ORDER_FREEZE: '下单冻结',
    ORDER_UNFREEZE: '撤单解冻',
    ORDER_SETTLE_OUT: '服务抵扣',
    ORDER_SETTLE_IN: '志愿入账',
    TRANSFER_OUT: '亲情转出',
    TRANSFER_IN: '亲情转入',
    MALL_EXCHANGE: '驿站兑换',
    MALL_REFUND: '撤单退币'
  }
  return (biz && map[biz]) || biz || '-'
}

export function directionLabel(dir?: string): string {
  const map: Record<string, string> = {
    IN: '入账',
    OUT: '支出',
    FREEZE: '冻结',
    UNFREEZE: '退回'
  }
  return (dir && map[dir]) || dir || '-'
}

export function exchangeStatusLabel(status?: string): string {
  const map: Record<string, string> = {
    PENDING_VERIFY: '待核销',
    VERIFIED: '已核销',
    CANCELLED: '已撤单'
  }
  return (status && map[status]) || status || '-'
}

export function reviewDecisionLabel(decision?: string): string {
  const map: Record<string, string> = {
    PENDING: '待人工复核',
    APPROVED_ORIGINAL: '原样通过',
    APPROVED_ADJUSTED: '调时长通过',
    REJECTED: '驳回判刷单'
  }
  return (decision && map[decision]) || decision || '-'
}

export function parseRiskTags(raw?: string | null): string[] {
  if (!raw) return []
  const map: Record<string, string> = {
    LOW_RATING: '低分差评',
    COMPLAINT: '用户申诉',
    DURATION_SHORT: '时长过短',
    DURATION_LONG: '严重超时',
    GEOFENCE_EXCEED: '围栏偏离'
  }
  try {
    const arr = JSON.parse(raw)
    if (Array.isArray(arr)) return arr.map((k) => map[String(k)] || String(k))
  } catch {}
  return [raw]
}

export function parseAuditFields(raw?: string | null): string[] {
  if (!raw) return []
  const map: Record<string, string> = {
    idCard: '身份证号',
    phone: '联系电话',
    roomNo: '详细门牌',
    chronicDiseases: '慢病备注'
  }
  try {
    const arr = JSON.parse(raw)
    if (Array.isArray(arr)) return arr.map((k) => map[String(k)] || String(k))
  } catch {}
  return [raw]
}
