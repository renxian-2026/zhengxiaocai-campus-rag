<template>
  <LoginShell
    variant="student"
    title="有问题，问郑小财"
    subtitle="面向全校师生的校园知识问答助手，覆盖教务、办事、图书馆与校园卡等常见问题。"
    :features="features"
  >
    <div class="card">
      <div class="badge">STUDENT</div>
      <h2>{{ isRegister ? '学生注册' : '学生登录' }}</h2>
      <p class="hint">提问校园制度、办事流程，答案可追溯知识库来源</p>
      <el-form v-if="!isRegister" :model="loginForm" @keyup.enter="onLogin">
        <el-form-item>
          <el-input v-model="loginForm.username" size="large" placeholder="请输入学号" prefix-icon="User" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="loginForm.password" size="large" type="password" show-password placeholder="请输入密码" prefix-icon="Lock" />
        </el-form-item>
        <el-button class="submit" type="primary" size="large" :loading="loading" @click="onLogin">进入问答</el-button>
      </el-form>
      <el-form v-else :model="regForm">
        <el-form-item>
          <el-input v-model="regForm.username" size="large" placeholder="学号" prefix-icon="Postcard" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="regForm.real_name" size="large" placeholder="真实姓名" prefix-icon="Avatar" />
        </el-form-item>
        <el-form-item>
          <el-select v-model="regForm.gender" size="large" style="width: 100%">
            <el-option label="男" value="男" />
            <el-option label="女" value="女" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-input v-model="regForm.password" size="large" type="password" show-password placeholder="密码" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="regForm.confirm_password" size="large" type="password" show-password placeholder="确认密码" />
        </el-form-item>
        <el-button class="submit" type="primary" size="large" :loading="loading" @click="onRegister">立即注册</el-button>
      </el-form>
      <div class="switch" @click="isRegister = !isRegister">
        {{ isRegister ? '已有账号？返回登录' : '没有账号？立即注册' }}
      </div>
      <div class="foot">测试学号 2022010101 / 密码 123456</div>
    </div>
  </LoginShell>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import LoginShell from '../../components/LoginShell.vue'
import { userLogin, userRegister } from '../../api'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const isRegister = ref(false)
const loginForm = reactive({ username: '2022010101', password: '123456' })
const regForm = reactive({
  username: '',
  real_name: '',
  gender: '男',
  password: '123456',
  confirm_password: '123456'
})

const features = [
  '随时咨询校园办事指南',
  '答案来自官方知识库，可追溯来源',
  '支持点赞点踩，持续优化回答',
  '常见问题与公告同步查阅'
]

const onLogin = async () => {
  loading.value = true
  try {
    const res = await userLogin(loginForm)
    auth.setUser(res.data.token, res.data.user)
    ElMessage.success('登录成功')
    router.push('/app/chat')
  } finally {
    loading.value = false
  }
}

const onRegister = async () => {
  if (regForm.password !== regForm.confirm_password) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    const res = await userRegister(regForm)
    auth.setUser(res.data.token, res.data.user)
    ElMessage.success('注册成功')
    router.push('/app/chat')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.card {
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: 30px 28px 24px;
  box-shadow: var(--shadow-2);
}
.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border-radius: var(--radius-pill);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-weight: 800;
  font-size: 12px;
  letter-spacing: 1px;
}
.badge::before {
  content: '';
  width: 6px; height: 6px;
  border-radius: 50%;
  background: var(--brand-green);
}
h2 { margin: 14px 0 6px; font-size: 26px; color: var(--font-title); }
.hint { margin: 0 0 20px; color: var(--font-secondary); font-size: 13px; line-height: 1.6; }
.submit {
  width: 100%;
  height: 46px;
  font-size: 16px;
  letter-spacing: 1px;
}
.switch { margin-top: 14px; text-align: center; color: var(--color-primary); cursor: pointer; font-size: 13px; }
.switch:hover { text-decoration: underline; }
.foot {
  margin-top: 10px; padding-top: 12px; text-align: center;
  color: var(--font-placeholder); font-size: 12px;
  border-top: 1px dashed var(--border-color-light);
}
</style>
