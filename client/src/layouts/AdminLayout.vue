<template>
  <el-container class="layout">
    <!-- ==================== 侧栏 ==================== -->
    <el-aside :width="collapsed ? '64px' : '232px'" class="aside">
      <div class="brand">
        <span class="brand-ip" aria-hidden="true">
          <img class="brand-avatar" src="/digital-human/zhengcai_logo.png" alt="" draggable="false" />
        </span>
        <span v-show="!collapsed" class="brand-text">校园问答后台</span>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="$route.path"
          router
          :collapse="collapsed"
          :collapse-transition="false"
          class="side-menu"
          background-color="transparent"
          text-color="rgba(255,255,255,.74)"
          active-text-color="#ffffff"
        >
          <el-menu-item index="/admin/home">
            <el-icon><DataAnalysis /></el-icon>
            <template #title>数据概览</template>
          </el-menu-item>
          <el-sub-menu index="kb">
            <template #title>
              <el-icon><FolderOpened /></el-icon>
              <span>知识库管理</span>
            </template>
            <el-menu-item index="/admin/kb/category">
              <el-icon><Menu /></el-icon>
              <template #title>知识库分类</template>
            </el-menu-item>
            <el-menu-item index="/admin/kb/document">
              <el-icon><Document /></el-icon>
              <template #title>知识库文件</template>
            </el-menu-item>
          </el-sub-menu>
          <el-sub-menu index="chat">
            <template #title>
              <el-icon><ChatDotRound /></el-icon>
              <span>问答管理</span>
            </template>
            <el-menu-item index="/admin/chat/session">
              <el-icon><ChatLineRound /></el-icon>
              <template #title>问答会话</template>
            </el-menu-item>
            <el-menu-item index="/admin/chat/message">
              <el-icon><Comment /></el-icon>
              <template #title>问答记录</template>
            </el-menu-item>
            <el-menu-item index="/admin/feedback">
              <el-icon><ChatLineSquare /></el-icon>
              <template #title>问答反馈</template>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item index="/admin/faq">
            <el-icon><QuestionFilled /></el-icon>
            <template #title>常见问题</template>
          </el-menu-item>
          <el-menu-item index="/admin/notice">
            <el-icon><Bell /></el-icon>
            <template #title>校园公告</template>
          </el-menu-item>
          <el-menu-item index="/admin/users">
            <el-icon><User /></el-icon>
            <template #title>学生管理</template>
          </el-menu-item>
          <el-menu-item index="/admin/log">
            <el-icon><Notebook /></el-icon>
            <template #title>操作日志</template>
          </el-menu-item>
          <el-menu-item index="/admin/config">
            <el-icon><Setting /></el-icon>
            <template #title>系统参数</template>
          </el-menu-item>
        </el-menu>
      </el-scrollbar>

      <div class="aside-foot">
        <el-button
          class="collapse-btn"
          text
          circle
          :title="collapsed ? '展开侧栏' : '收起侧栏'"
          @click="toggleCollapse"
        >
          <el-icon><ArrowLeft v-if="!collapsed" /><ArrowRight v-else /></el-icon>
        </el-button>
      </div>
    </el-aside>

    <!-- ==================== 主区 ==================== -->
    <el-container class="body">
      <el-header class="header">
        <div class="crumb">{{ $route.meta.title || '管理后台' }}</div>

        <div class="header-right">
          <button class="search-trigger" @click="openSearch">
            <el-icon><Search /></el-icon>
            <span>搜索页面或学生</span>
            <kbd>Ctrl K</kbd>
          </button>

          <el-button class="icon-btn" text circle :title="isDark ? '切换到浅色主题' : '切换到深色主题'" @click="toggleTheme">
            <el-icon :size="17"><Sunny v-if="isDark" /><Moon v-else /></el-icon>
          </el-button>

          <el-dropdown @command="onCommand">
            <div class="userbox">
              <el-avatar :size="32" :src="avatarUrl" />
              <span class="uname">{{ auth.adminUser?.nickname || '管理员' }}</span>
              <el-icon class="caret"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="front">前往学生端</el-dropdown-item>
                <el-dropdown-item command="logout" divided>安全退出</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>

    <!-- ==================== 全局搜索（Ctrl+K） ==================== -->
    <el-dialog
      v-model="searchVisible"
      width="560px"
      top="10vh"
      :show-close="false"
      class="global-search"
      @closed="resetSearch"
    >
      <el-input
        v-model="searchKw"
        size="large"
        placeholder="搜索页面或学生（学号 / 姓名 / 手机）"
        prefix-icon="Search"
        clearable
        @keyup.esc="searchVisible = false"
      />
      <div class="search-body">
        <div v-if="!searchKw" class="search-hint">输入关键词后回车：可快速跳转页面，或直接在学生库里检索。</div>
        <template v-else>
          <div v-if="matchedMenus.length" class="search-group">
            <div class="sg-title">页面</div>
            <div v-for="m in matchedMenus" :key="m.path" class="sg-item" @click="goPath(m.path)">
              <span class="sg-name">{{ m.title }}</span>
              <span class="sg-path">{{ m.path }}</span>
            </div>
          </div>
          <div v-if="students.length" class="search-group">
            <div class="sg-title">学生</div>
            <div v-for="s in students" :key="s.id" class="sg-item" @click="goPath('/admin/users')">
              <span class="sg-name">{{ s.realName }} · {{ s.username }}</span>
              <span class="sg-path">{{ s.college || '—' }}</span>
            </div>
          </div>
          <div v-if="!matchedMenus.length && !students.length && !searching" class="search-hint">没有匹配结果</div>
          <div v-if="searching" class="search-hint">检索中…</div>
        </template>
      </div>
    </el-dialog>
  </el-container>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useTheme } from '../composables/useTheme'
import { fetchUsers } from '../api'

const router = useRouter()
const auth = useAuthStore()
const { isDark, toggleTheme } = useTheme()

const avatarUrl = computed(() => auth.adminUser?.avatar || '/uploads/avatar/admin.png')

/* ---------------- 侧栏折叠 ---------------- */
const COLLAPSE_KEY = 'adminSideCollapsed'
const collapsed = ref(false)
const toggleCollapse = () => {
  collapsed.value = !collapsed.value
  try { localStorage.setItem(COLLAPSE_KEY, collapsed.value ? '1' : '0') } catch (e) { /* 忽略 */ }
}

/* ---------------- 全局搜索 ---------------- */
const searchVisible = ref(false)
const searchKw = ref('')
const students = ref([])
const searching = ref(false)
let searchTimer = null

/** 可搜索的页面清单：直接取自路由表，新增页面自动生效 */
const menuRoutes = computed(() =>
  router.getRoutes()
    .filter((r) => r.path.startsWith('/admin') && r.meta?.title && !r.path.includes(':'))
    .map((r) => ({ path: r.path, title: r.meta.title }))
)

const matchedMenus = computed(() => {
  const kw = searchKw.value.trim().toLowerCase()
  if (!kw) return []
  return menuRoutes.value.filter((m) => m.title.toLowerCase().includes(kw))
})

/** 关键词变化时防抖检索学生库 */
watch(searchKw, (kw) => {
  clearTimeout(searchTimer)
  const k = kw.trim()
  if (!k) { students.value = []; return }
  searchTimer = setTimeout(async () => {
    searching.value = true
    try {
      const res = await fetchUsers({ page: 1, size: 5, keyword: k, status: -1 })
      students.value = res.data.records || []
    } catch (e) {
      students.value = []
    } finally {
      searching.value = false
    }
  }, 300)
})

const openSearch = () => {
  searchVisible.value = true
  searchKw.value = ''
  students.value = []
}
const resetSearch = () => {
  searchKw.value = ''
  students.value = []
}
const goPath = (path) => {
  searchVisible.value = false
  router.push(path)
}

/** Ctrl/⌘ + K 唤起全局搜索 */
const onKeydown = (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    openSearch()
  }
}

onMounted(() => {
  try {
    const s = localStorage.getItem(COLLAPSE_KEY)
    if (s === '0' || s === '1') collapsed.value = s === '1'
    else collapsed.value = window.innerWidth < 1280
  } catch (e) {
    collapsed.value = window.innerWidth < 1280
  }
  window.addEventListener('keydown', onKeydown)
})
onUnmounted(() => {
  window.removeEventListener('keydown', onKeydown)
  clearTimeout(searchTimer)
})

/* ---------------- 用户菜单 ---------------- */
const onCommand = (cmd) => {
  if (cmd === 'profile') router.push('/admin/profile')
  if (cmd === 'front') router.push('/app/chat')
  if (cmd === 'logout') {
    auth.logoutAdmin()
    router.push('/admin/login')
  }
}
</script>

<style scoped>
.layout { height: 100vh; overflow: hidden; }

/* ---------------- 侧栏 ---------------- */
.aside {
  background: var(--bg-sidebar);
  display: flex;
  flex-direction: column;
  min-height: 0;
  transition: width .2s ease;
}
.brand {
  height: var(--header-h);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255, 255, 255, .08);
}
.brand-ip {
  position: relative;
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  margin-left: 3px;
}
/* 郑小财 Logo 吉祥物（透明底 PNG，完整展示不裁切） */
.brand-avatar {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.brand-text {
  font-weight: 700;
  font-size: 14.5px;
  color: #fff;
  letter-spacing: .5px;
  white-space: nowrap;
}

.menu-scroll { flex: 1; min-height: 0; }
.side-menu { border-right: none; }
.side-menu :deep(.el-menu-item),
.side-menu :deep(.el-sub-menu__title) {
  height: 44px;
  line-height: 44px;
  margin: 2px 8px;
  border-radius: var(--radius-md);
}
.side-menu :deep(.el-menu-item.is-active) {
  background: rgba(255, 255, 255, .12) !important;
  color: #fff;
  position: relative;
}
/* 当前项左侧 3px 萌芽绿指示条（方案 C） */
.side-menu :deep(.el-menu-item.is-active)::before {
  content: '';
  position: absolute;
  left: -8px;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 18px;
  border-radius: 0 3px 3px 0;
  background: var(--brand-green);
}
.side-menu :deep(.el-menu-item:hover),
.side-menu :deep(.el-sub-menu__title:hover) {
  background: rgba(255, 255, 255, .07) !important;
}
.side-menu :deep(.el-sub-menu .el-menu) { background: transparent; }
.side-menu :deep(.el-sub-menu .el-menu-item) { padding-left: 44px !important; }

.aside-foot {
  flex-shrink: 0;
  padding: 8px;
  display: flex;
  justify-content: flex-end;
  border-top: 1px solid rgba(255, 255, 255, .08);
}
.collapse-btn { color: rgba(255, 255, 255, .66); }
.collapse-btn:hover { color: #fff; background: rgba(255, 255, 255, .1); }

/* ---------------- 主区 ---------------- */
.body { flex: 1; min-width: 0; display: flex; flex-direction: column; }

.header {
  height: var(--header-h);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 20px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-color-light);
}
.crumb { font-weight: 600; color: var(--font-title); font-size: 15px; }

.header-right { display: flex; align-items: center; gap: 10px; }

.search-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 34px;
  padding: 0 10px 0 12px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--bg-muted);
  color: var(--font-secondary);
  font-size: 13px;
  cursor: pointer;
  transition: all .18s ease;
}
.search-trigger:hover { border-color: var(--color-primary); color: var(--color-primary); }
.search-trigger kbd {
  padding: 1px 6px;
  border-radius: var(--radius-sm);
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  font-size: 11px;
  font-family: inherit;
  color: var(--font-placeholder);
}
.icon-btn { color: var(--font-secondary); }

.userbox {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: var(--radius-md);
  transition: background .18s ease;
}
.userbox:hover { background: var(--bg-hover); }
.uname { font-size: 13px; color: var(--font-body); }
.caret { color: var(--font-placeholder); font-size: 12px; }

.main {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 18px 20px;
  background: var(--bg-page);
}

/* ---------------- 全局搜索弹窗 ---------------- */
.search-body { margin-top: 12px; max-height: 46vh; overflow: auto; }
.search-hint { padding: 18px 4px; font-size: 13px; color: var(--font-secondary); text-align: center; }
.search-group { margin-bottom: 10px; }
.sg-title {
  font-size: 12px;
  color: var(--font-placeholder);
  margin: 6px 4px;
  letter-spacing: .5px;
}
.sg-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: background .15s ease;
}
.sg-item:hover { background: var(--color-primary-soft); }
.sg-name { font-size: 14px; color: var(--font-body); }
.sg-path { font-size: 12px; color: var(--font-placeholder); }

@media (max-width: 900px) {
  .search-trigger span, .search-trigger kbd, .uname { display: none; }
  .main { padding: 12px; }
}
</style>
