import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 120000
})

request.interceptors.request.use((config) => {
  const path = window.location.pathname || ''
  const isAdmin = path.startsWith('/admin')
  const token = localStorage.getItem(isAdmin ? 'adminToken' : 'userToken')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (res) => {
    const data = res.data
    if (data && typeof data.code !== 'undefined' && data.code !== 200) {
      ElMessage.error(data.msg || '请求失败')
      if (data.code === 401) {
        const path = window.location.pathname || ''
        if (path.startsWith('/admin')) {
          localStorage.removeItem('adminToken')
          router.push('/admin/login')
        } else {
          localStorage.removeItem('userToken')
          router.push('/login')
        }
      }
      return Promise.reject(data)
    }
    return data
  },
  (err) => {
    ElMessage.error(err.message || '网络异常')
    return Promise.reject(err)
  }
)

export default request
