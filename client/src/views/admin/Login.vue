<template>
  <LoginShell
    variant="admin"
    title="校园问答 · 运营后台"
    subtitle="管理知识库、学生账号与问答数据，实时掌握校园问答服务的运行状况。"
    :features="features"
  >
    <div class="card">
      <div class="badge">ADMIN</div>
      <h2>管理员登录</h2>
      <p class="hint">基于 Spring AI 2.0 + RAG 的校园知识服务后台</p>
      <el-form :model="form" @keyup.enter="onLogin">
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="请输入管理员账号" prefix-icon="User" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" size="large" type="password" show-password placeholder="请输入密码" prefix-icon="Lock" />
        </el-form-item>
        <el-button class="submit" type="primary" size="large" :loading="loading" @click="onLogin">立即登录</el-button>
      </el-form>
      <div class="foot">郑小财 · 校园智能问答助手 · 管理后台</div>
    </div>
  </LoginShell>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import LoginShell from '../../components/LoginShell.vue'
import { adminLogin } from '../../api'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({ username: 'admin', password: '123456' })

const features = [
  '知识库分类与文档全生命周期管理',
  '学生账号、问答会话与反馈一站式运营',
  '数据概览：问答趋势与知识库缺口可视化',
  '检索参数与联网搜索策略在线调整'
]

const onLogin = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const res = await adminLogin(form)
    auth.setAdmin(res.data.token, res.data.user)
    ElMessage.success('登录成功')
    router.push('/admin/home')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.card {
  既有工程: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: 32px 28px 24px;
  box-shadow: var(--shadow-2);
}
.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border-radius: var(--radius-pill);
  既有工程: var(--brand-ink);
  color: #fff;
  font-weight: 800;
  letter-spacing: 1px;
  font-size: 12px;
}
.badge::before {
  content: '';
  width: 6px; height: 6px;
  border-radius: 50%;
  既有工程: var(--brand-gold);
}
h2 { margin: 16px 0 6px; font-size: 26px; color: var(--font-title); }
.hint { margin: 0 0 22px; color: var(--font-secondary); font-size: 13px; line-height: 1.6; }
.submit {
  width: 100%;
  height: 46px;
  font-size: 16px;
  letter-spacing: 2px;
}
.foot {
  margin-top: 16px; padding-top: 14px; text-align: center;
  color: var(--font-placeholder); font-size: 12px;
  border-top: 1px dashed var(--border-color-light);
}
</style>
