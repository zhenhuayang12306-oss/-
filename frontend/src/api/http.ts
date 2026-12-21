import axios from 'axios'
import { ElMessage } from 'element-plus'
import { showFailToast } from 'vant'

/**
 * 双端隔离错误提示：移动端 /m/* 严格使用 Vant 4 Toast，PC 端使用 Element Plus Message
 */
function notifyError(msg: string) {
  if (window.location.pathname.startsWith('/m')) {
    showFailToast({ message: msg, position: 'bottom' })
  } else {
    ElMessage.error(msg)
  }
}

const http = axios.create({
  baseURL: '/api/v1',
  timeout: 15000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('ec_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && typeof body.code === 'number' && body.code !== 200) {
      notifyError(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (err) => {
    const status = err?.response?.status
    const msg = err?.response?.data?.message || err.message || '网络请求异常'
    if (status === 401) {
      localStorage.removeItem('ec_token')
      localStorage.removeItem('ec_user')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    notifyError(msg)
    return Promise.reject(err)
  }
)

export default http
