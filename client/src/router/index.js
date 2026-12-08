import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', component: () => import('../views/user/Login.vue'), meta: { public: true } },
  {
    path: '/app',
    component: () => import('../layouts/UserLayout.vue'),
    children: [
      { path: 'chat', component: () => import('../views/user/Chat.vue') },
      { path: 'faq', component: () => import('../views/user/Faq.vue') },
      { path: 'notice', component: () => import('../views/user/Notice.vue') },
      { path: 'profile', component: () => import('../views/user/Profile.vue') }
    ]
  },
  { path: '/admin/login', component: () => import('../views/admin/Login.vue'), meta: { public: true } },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    children: [
      { path: '', redirect: '/admin/home' },
      { path: 'home', component: () => import('../views/admin/Home.vue'), meta: { title: '数据概览' } },
      { path: 'profile', component: () => import('../views/admin/Profile.vue'), meta: { title: '个人中心' } },
      { path: 'users', component: () => import('../views/admin/Users.vue'), meta: { title: '学生管理' } },
      { path: 'kb/category', component: () => import('../views/admin/knowledge/Category.vue'), meta: { title: '知识库分类' } },
      { path: 'kb/document', component: () => import('../views/admin/knowledge/Document.vue'), meta: { title: '知识库文件' } },
      { path: 'chat/session', component: () => import('../views/admin/chat/Session.vue'), meta: { title: '问答会话' } },
      { path: 'chat/message', component: () => import('../views/admin/chat/Message.vue'), meta: { title: '问答记录' } },
      { path: 'faq', component: () => import('../views/admin/Faq.vue'), meta: { title: '常见问题' } },
      { path: 'notice', component: () => import('../views/admin/Notice.vue'), meta: { title: '校园公告' } },
      { path: 'feedback', component: () => import('../views/admin/Feedback.vue'), meta: { title: '问答反馈' } },
      { path: 'log', component: () => import('../views/admin/Log.vue'), meta: { title: '操作日志' } },
      { path: 'config', component: () => import('../views/admin/Config.vue'), meta: { title: '系统参数' } }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (to.path.startsWith('/admin')) {
    if (!localStorage.getItem('adminToken')) return '/admin/login'
  } else if (to.path.startsWith('/app')) {
    if (!localStorage.getItem('userToken')) return '/login'
  }
  return true
})

export default router
