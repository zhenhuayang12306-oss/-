import { defineStore } from 'pinia'
import { authApi } from '@/api'

export interface UserInfo {
  id: number
  username: string
  realName: string
  phone?: string
  gridId?: number
  elderCareMode?: boolean
  roles: string[]
  permissions: string[]
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('ec_token') || '',
    user: JSON.parse(localStorage.getItem('ec_user') || 'null') as UserInfo | null
  }),
  getters: {
    isLoggedIn: (s) => !!s.token && !!s.user,
    roles: (s) => s.user?.roles || [],
    isAdmin: (s) => (s.user?.roles || []).includes('ROLE_ADMIN'),
    isGridWorker: (s) => (s.user?.roles || []).includes('ROLE_GRID_WORKER'),
    isVolunteer: (s) => (s.user?.roles || []).includes('ROLE_VOLUNTEER'),
    isFamily: (s) => (s.user?.roles || []).includes('ROLE_FAMILY'),
    isElder: (s) => (s.user?.roles || []).includes('ROLE_ELDER'),
    canAccessAdmin: (s) => {
      const r = s.user?.roles || []
      return r.includes('ROLE_ADMIN') || r.includes('ROLE_GRID_WORKER')
    }
  },
  actions: {
    setSession(token: string, user: UserInfo) {
      this.token = token
      this.user = user
      localStorage.setItem('ec_token', token)
      localStorage.setItem('ec_user', JSON.stringify(user))
    },
    async refreshMe() {
      const res: any = await authApi.me()
      this.user = res.data
      localStorage.setItem('ec_user', JSON.stringify(res.data))
    },
    async logout() {
      try {
        await authApi.logout()
      } catch {}
      this.token = ''
      this.user = null
      localStorage.removeItem('ec_token')
      localStorage.removeItem('ec_user')
    }
  }
})
