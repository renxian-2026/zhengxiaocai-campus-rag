<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="logo">
        <span class="logo-ip" aria-hidden="true">
          <img class="logo-avatar" src="/digital-human/zhengcai_logo.png" alt="" draggable="false" />
        </span>
        <span class="logo-text">校园智能问答</span>
      </div>

      <el-menu mode="horizontal" :default-active="$route.path" router class="nav">
        <el-menu-item index="/app/chat">智能问答</el-menu-item>
        <el-menu-item index="/app/faq">常见问题</el-menu-item>
        <el-menu-item index="/app/notice">校园公告</el-menu-item>
        <el-menu-item index="/app/profile">个人中心</el-menu-item>
      </el-menu>

      <div class="right">
        <el-button
          class="theme-btn"
          text
          circle
          :title="isDark ? '切换到浅色主题' : '切换到深色主题'"
          @click="toggleTheme"
        >
          <el-icon :size="17"><Sunny v-if="isDark" /><Moon v-else /></el-icon>
        </el-button>
        <el-avatar :size="30" :src="auth.userUser?.avatar || '/uploads/avatar/user1.png'" />
        <span class="uname">{{ auth.userUser?.realName }}</span>
        <el-button text @click="logout">退出</el-button>
      </div>
    </el-header>
    <el-main class="main">
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useTheme } from '../composables/useTheme'

const router = useRouter()
const auth = useAuthStore()
const { isDark, toggleTheme } = useTheme()

const logout = () => {
  auth.logoutUser()
  router.push('/login')
}
</script>

<style scoped>
.layout {
  height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--bg-page);
}
.header {
  height: var(--header-h);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 20px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-color-light);
  box-shadow: var(--shadow-1);
}
.logo {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 190px;
  flex-shrink: 0;
}
.logo-ip {
  position: relative;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
}
/* 郑小财 Logo 吉祥物（透明底 PNG，完整展示不裁切） */
.logo-avatar {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.logo-text {
  font-weight: 800;
  font-size: 15px;
  color: var(--font-title);
  letter-spacing: .5px;
}

.nav { flex: 1; border-bottom: none; min-width: 0; }
.nav :deep(.el-menu-item) { font-size: 14px; }

.right { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.uname { font-size: 13px; color: var(--font-body); }
.theme-btn { color: var(--font-secondary); }

.main {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 16px 20px;
  background: var(--bg-page);
}

@media (max-width: 900px) {
  .logo { width: auto; }
  .logo-text { display: none; }
  .uname { display: none; }
  .main { padding: 12px; }
}
</style>
