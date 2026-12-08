import request from '../utils/request'

/**
 * 服务端高品质语音合成（后端 CosyVoice · 龙安亲音色），返回 mp3 Blob。
 * 用原生 fetch 而非 request 实例：合成失败属可回退场景（自动切浏览器本地合成），
 * 静默抛错交由语音引擎处理，避免逐句弹出全局错误提示。
 */
export const synthTts = async (text) => {
  const path = window.location.pathname || ''
  const token = localStorage.getItem(path.startsWith('/admin') ? 'adminToken' : 'userToken')
  const resp = await fetch('/api/v1/dh/tts', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ text })
  })
  if (!resp.ok) throw new Error('tts http ' + resp.status)
  return await resp.blob()
}

export const adminLogin = (data) => request.post('/auth/admin/login', data)
export const userLogin = (data) => request.post('/auth/user/login', data)
export const userRegister = (data) => request.post('/auth/user/register', data)
export const getAdminInfo = () => request.get('/auth/admin/info')
export const getUserInfo = () => request.get('/auth/user/info')

export const updateAdminProfile = (data) => request.put('/profile/admin', data)
export const updateAdminPassword = (data) => request.put('/profile/admin/password', data)
export const uploadAdminAvatar = (file) => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/profile/admin/avatar', form)
}
export const updateUserProfile = (data) => request.put('/profile/user', data)
export const updateUserPassword = (data) => request.put('/profile/user/password', data)
export const uploadUserAvatar = (file) => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/profile/user/avatar', form)
}

export const fetchUsers = (params) => request.get('/users', { params })
export const createUser = (data) => request.post('/users', data)
export const updateUser = (id, data) => request.put(`/users/${id}`, data)
export const deleteUser = (id) => request.delete(`/users/${id}`)

export const fetchCategories = () => request.get('/kb/categories')
export const fetchCategoryOptions = () => request.get('/kb/categories/options')
export const createCategory = (data) => request.post('/kb/categories', data)
export const updateCategory = (id, data) => request.put(`/kb/categories/${id}`, data)
export const deleteCategory = (id) => request.delete(`/kb/categories/${id}`)
export const fetchDocuments = (params) => request.get('/kb/documents', { params })
export const uploadDocument = (form) => request.post('/kb/documents', form)
export const vectorizeDocument = (id) => request.post(`/kb/documents/${id}/vectorize`)
export const fetchChunks = (id, params) => request.get(`/kb/documents/${id}/chunks`, { params })
export const deleteDocument = (id) => request.delete(`/kb/documents/${id}`)

export const fetchFaq = (params) => request.get('/faq', { params })
export const fetchHotFaq = () => request.get('/faq/hot')
export const fetchFaqDetail = (id) => request.get(`/faq/${id}`)
export const createFaq = (data) => request.post('/faq', data)
export const updateFaq = (id, data) => request.put(`/faq/${id}`, data)
export const deleteFaq = (id) => request.delete(`/faq/${id}`)

export const fetchNotices = (params) => request.get('/notices', { params })
export const fetchNoticeDetail = (id) => request.get(`/notices/${id}`)
export const createNotice = (data) => request.post('/notices', data)
export const updateNotice = (id, data) => request.put(`/notices/${id}`, data)
export const deleteNotice = (id) => request.delete(`/notices/${id}`)

export const fetchFeedback = (params) => request.get('/feedback', { params })
export const sendFeedback = (data) => request.post('/feedback', data)

export const fetchLogs = (params) => request.get('/logs', { params })
export const fetchConfig = () => request.get('/config')
export const saveConfig = (data) => request.put('/config', data)
export const fetchOverview = () => request.get('/stats/overview')
export const fetchCharts = () => request.get('/stats/charts')

export const fetchSessions = () => request.get('/chat/sessions')
export const createSession = () => request.post('/chat/sessions')
export const renameSession = (id, data) => request.put(`/chat/sessions/${id}`, data)
export const deleteSession = (id) => request.delete(`/chat/sessions/${id}`)
export const fetchMessages = (id) => request.get(`/chat/sessions/${id}/messages`)
export const fetchAdminSessions = (params) => request.get('/chat/admin/sessions', { params })
export const fetchAdminMessages = (params) => request.get('/chat/admin/messages', { params })
