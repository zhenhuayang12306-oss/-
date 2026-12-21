import http from './http'

// ===== 认证与 RBAC =====
export const authApi = {
  login: (data: { username: string; password: string }) => http.post('/auth/login', data),
  logout: () => http.post('/auth/logout'),
  me: () => http.get('/auth/me'),
  updateCareMode: (elderCareMode: boolean) => http.patch('/auth/me/care-mode', { elderCareMode }),
  listUsers: (params?: any) => http.get('/admin/users', { params }),
  createUser: (data: any) => http.post('/admin/users', data),
  updateUserRoles: (id: number, roles: string[]) => http.put(`/admin/users/${id}/roles`, { roles }),
  listRoles: () => http.get('/admin/roles')
}

// ===== 网格、类目、参数、审计 =====
export const systemApi = {
  listGrids: () => http.get('/grids'),
  saveGrid: (data: any) => http.post('/admin/grids', data),
  saveBuilding: (data: any) => http.post('/admin/buildings', data),
  listCategories: (includeDisabled = false) => http.get('/categories', { params: { includeDisabled } }),
  listConfigs: (group?: string) => http.get('/admin/configs', { params: { group } }),
  updateDispatchWeights: (data: { distance: number; skill: number; rating: number; load: number }) =>
    http.put('/admin/configs/dispatch-weights', data),
  batchUpdateConfigs: (data: Record<string, string>) => http.put('/admin/configs/batch', data),
  listAuditLogs: (params?: any) => http.get('/admin/audit-logs/sensitive', { params })
}

// ===== 老人档案与亲情绑定 =====
export const elderApi = {
  create: (data: any) => http.post('/elders', data),
  list: (params?: any) => http.get('/elders', { params }),
  myProfile: () => http.get('/elders/my-profile'),
  detail: (id: number) => http.get(`/elders/${id}`),
  unmask: (id: number, data: { reason: string; fields?: string[] }) => http.post(`/elders/${id}/unmask`, data),
  claim: (id: number, data: { username?: string; phone: string; password?: string }) => http.post(`/elders/${id}/claim`, data),
  applyBind: (data: { elderName: string; idCardLast4?: string; relationType?: string }) => http.post('/family-binds', data),
  myBoundElders: () => http.get('/family-binds/my-elders'),
  auditBind: (id: number, approve: boolean) => http.put(`/admin/family-binds/${id}/audit`, { approve })
}

// ===== 工单、抢单、智能派单、履约、复核 =====
export const orderApi = {
  create: (data: any) => http.post('/orders', data),
  cancel: (id: number) => http.post(`/orders/${id}/cancel`),
  listPool: (params?: any) => http.get('/orders/pool', { params }),
  listAdmin: (params?: any) => http.get('/admin/orders', { params }),
  listMy: (params?: any) => http.get('/orders/my', { params }),
  detail: (id: number) => http.get(`/orders/${id}`),
  grab: (id: number) => http.post(`/orders/${id}/grab`),
  recommendVolunteers: (id: number) => http.get(`/orders/${id}/recommend-volunteers`),
  dispatch: (id: number, data: { volunteerUserId: number; scoreSnapshot?: any }) => http.post(`/orders/${id}/dispatch`, data),
  uploadWatermark: (file: File, gridLabel: string, orderNo: string) => {
    const fd = new FormData()
    fd.append('file', file)
    fd.append('gridLabel', gridLabel)
    fd.append('orderNo', orderNo)
    return http.post('/files/watermark-upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  checkIn: (id: number, data: any) => http.post(`/orders/${id}/check-in`, data),
  checkOut: (id: number, data: any) => http.post(`/orders/${id}/check-out`, data),
  evaluate: (id: number, data: any) => http.post(`/orders/${id}/evaluate`, data),
  listReviews: (params?: any) => http.get('/admin/reviews', { params }),
  submitFieldNote: (orderId: number, fieldNote: string) => http.post(`/grid/reviews/${orderId}/field-note`, { fieldNote }),
  decideReview: (orderId: number, data: any) => http.post(`/admin/reviews/${orderId}/decide`, data)
}

// ===== 时间银行与爱心驿站 =====
export const timebankApi = {
  getAccount: (elderId?: number) => http.get('/timebank/account', { params: { elderId } }),
  listLedgers: (params?: any) => http.get('/timebank/ledgers', { params }),
  transfer: (data: { targetElderId: number; amount: number; remark?: string }) => http.post('/timebank/transfer', data),
  grantSubsidy: (data: { elderId: number; amount: number; remark?: string }) => http.post('/admin/timebank/subsidy/grant', data),
  listMallItems: (includeOffShelf = false) => http.get('/mall/items', { params: { includeOffShelf } }),
  saveMallItem: (data: any) => http.post('/admin/mall/items', data),
  exchange: (data: { itemId: number; quantity: number }) => http.post('/mall/exchanges', data),
  myExchanges: (params?: any) => http.get('/mall/exchanges/my', { params }),
  allExchanges: (params?: any) => http.get('/admin/mall/exchanges', { params }),
  cancelExchange: (id: number) => http.post(`/mall/exchanges/${id}/cancel`),
  verifyExchange: (verifyCode: string) => http.post('/admin/mall/exchanges/verify', { verifyCode })
}

// ===== 态势感知大屏（居委会管理员专属） =====
export const dashboardApi = {
  overview: (params?: any) => http.get('/dashboard/overview', { params }),
  elderStructure: (params?: any) => http.get('/dashboard/elder-structure', { params }),
  orderTrend: (params?: any) => http.get('/dashboard/order-trend', { params }),
  gridHeatmap: (params?: any) => http.get('/dashboard/grid-heatmap', { params }),
  slaMetrics: (params?: any) => http.get('/dashboard/sla-metrics', { params }),
  volunteerRank: (params?: any) => http.get('/dashboard/volunteer-rank', { params }),
  liveAlerts: (params?: any) => http.get('/dashboard/live-alerts', { params })
}

// ===== 网格员专属一线工作台 =====
export const gridApi = {
  workbench: (gridId?: number) => http.get('/grid/workbench', { params: { gridId } })
}
