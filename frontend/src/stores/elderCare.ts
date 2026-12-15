import { defineStore } from 'pinia'
import { authApi } from '@/api'

export const useElderCareStore = defineStore('elderCare', {
  state: () => ({
    enabled: localStorage.getItem('ec_care_mode') === '1'
  }),
  actions: {
    applyTheme() {
      if (this.enabled) {
        document.documentElement.dataset.theme = 'elder-care'
      } else {
        delete document.documentElement.dataset.theme
      }
    },
    setEnabled(val: boolean, syncServer = false) {
      this.enabled = val
      localStorage.setItem('ec_care_mode', val ? '1' : '0')
      this.applyTheme()
      if (syncServer) {
        authApi.updateCareMode(val).catch(() => {})
      }
    },
    toggle() {
      this.setEnabled(!this.enabled, true)
    }
  }
})
