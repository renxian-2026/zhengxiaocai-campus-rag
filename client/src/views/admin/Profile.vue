<template>
  <!-- 管理员个人中心：左右布局，左侧头像，右侧资料与密码 -->
  <div class="profile-page">
    <div class="profile-hero">
      <div class="hero-text">
        <h2>个人中心</h2>
        <p>管理账号资料、头像与登录密码</p>
      </div>
    </div>

    <div class="page-card profile">
      <!-- 左侧：头像与基本信息 -->
      <aside class="left">
        <div class="avatar-wrap">
          <el-avatar :size="112" :src="form.avatar || '/uploads/avatar/admin.png'" />
          <el-upload class="avatar-upload" :show-file-list="false" :http-request="doUpload" accept="image/*">
            <div class="avatar-mask">
              <el-icon :size="22"><Camera /></el-icon>
              <span>更换头像</span>
            </div>
          </el-upload>
        </div>
        <h3 class="name">{{ form.nickname || '管理员' }}</h3>
        <p class="account">账号 {{ form.username || '-' }}</p>
        <div class="meta">
          <span class="tag">管理员</span>
          <span class="tag soft">{{ form.gender || '男' }}</span>
        </div>
        <ul class="info-list">
          <li>
            <el-icon><Phone /></el-icon>
            <span>{{ form.phone || '未填写手机号' }}</span>
          </li>
          <li>
            <el-icon><Message /></el-icon>
            <span>{{ form.email || '未填写邮箱' }}</span>
          </li>
        </ul>
      </aside>

      <!-- 右侧：个人资料 / 修改密码 -->
      <section class="right">
        <el-tabs v-model="activeTab" class="profile-tabs">
          <el-tab-pane name="info">
            <template #label>
              <span class="tab-label"><el-icon><User /></el-icon>个人资料</span>
            </template>
            <div class="panel-head">
              <h4>基本资料</h4>
              <p>完善个人信息，便于系统识别与联系</p>
            </div>
            <el-form :model="form" label-width="90px" class="profile-form" @submit.prevent>
              <el-form-item label="账号">
                <el-input v-model="form.username" disabled />
              </el-form-item>
              <el-form-item label="昵称">
                <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="32" show-word-limit />
              </el-form-item>
              <el-form-item label="性别">
                <el-radio-group v-model="form.gender">
                  <el-radio value="男">男</el-radio>
                  <el-radio value="女">女</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="手机号">
                <el-input v-model="form.phone" placeholder="请输入手机号" />
              </el-form-item>
              <el-form-item label="邮箱">
                <el-input v-model="form.email" placeholder="请输入邮箱" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
                <el-button @click="load">重置</el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane name="password">
            <template #label>
              <span class="tab-label"><el-icon><Lock /></el-icon>修改密码</span>
            </template>
            <div class="panel-head">
              <h4>安全设置</h4>
              <p>定期修改密码，保障账号安全</p>
            </div>
            <el-form :model="pwd" label-width="90px" class="profile-form" @submit.prevent>
              <el-form-item label="原密码">
                <el-input v-model="pwd.old_password" type="password" show-password placeholder="请输入原密码" />
              </el-form-item>
              <el-form-item label="新密码">
                <el-input v-model="pwd.new_password" type="password" show-password placeholder="请输入新密码" />
              </el-form-item>
              <el-form-item label="确认密码">
                <el-input v-model="pwd.confirm_password" type="password" show-password placeholder="请再次输入新密码" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="pwdSaving" @click="savePwd">修改密码</el-button>
                <el-button @click="resetPwd">清空</el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>
  </div>
</template>

<script setup>
/**
 * 管理员个人中心页面
 * 功能：头像上传、个人资料修改、密码修改
 */
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminInfo, updateAdminProfile, updateAdminPassword, uploadAdminAvatar } from '../../api'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const activeTab = ref('info')
const saving = ref(false)
const pwdSaving = ref(false)

/** 个人资料表单 */
const form = reactive({
  username: '',
  nickname: '',
  gender: '男',
  phone: '',
  email: '',
  avatar: ''
})

/** 修改密码表单 */
const pwd = reactive({
  old_password: '',
  new_password: '',
  confirm_password: ''
})

/** 加载管理员信息 */
const load = async () => {
  const res = await getAdminInfo()
  Object.assign(form, res.data)
  if (!form.gender) form.gender = '男'
  auth.setAdmin(auth.adminToken, res.data)
}

/** 保存个人资料 */
const saveProfile = async () => {
  if (!form.nickname?.trim()) return ElMessage.warning('请填写昵称')
  saving.value = true
  try {
    const res = await updateAdminProfile(form)
    auth.setAdmin(auth.adminToken, res.data)
    ElMessage.success('资料已更新')
  } finally {
    saving.value = false
  }
}

/** 修改密码 */
const savePwd = async () => {
  if (!pwd.old_password || !pwd.new_password) return ElMessage.warning('请填写完整密码信息')
  if (pwd.new_password !== pwd.confirm_password) return ElMessage.warning('两次密码不一致')
  pwdSaving.value = true
  try {
    await updateAdminPassword(pwd)
    ElMessage.success('密码已修改')
    resetPwd()
  } finally {
    pwdSaving.value = false
  }
}

/** 清空密码表单 */
const resetPwd = () => {
  pwd.old_password = ''
  pwd.new_password = ''
  pwd.confirm_password = ''
}

/** 上传头像 */
const doUpload = async ({ file }) => {
  const res = await uploadAdminAvatar(file)
  form.avatar = res.data.avatar
  auth.setAdmin(auth.adminToken, res.data.user)
  ElMessage.success('头像已更新')
}

load()
</script>

<style scoped>
.profile-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.profile-hero {
  border-radius: 14px;
  padding: 22px 28px;
  color: #fff;
  background:
    radial-gradient(circle at 85% 20%, rgba(255, 255, 255, 0.22), transparent 40%),
    linear-gradient(120deg, var(--brand-ink) 0%, #22406B 55%, var(--brand-blue) 100%);
  box-shadow: var(--shadow-2);
}

.hero-text h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.hero-text p {
  margin: 8px 0 0;
  opacity: 0.88;
  font-size: 14px;
}

.profile {
  display: flex;
  gap: 0;
  min-height: 480px;
  padding: 0;
  overflow: hidden;
}

.left {
  width: 280px;
  flex-shrink: 0;
  padding: 36px 24px 28px;
  text-align: center;
  background: linear-gradient(180deg, #f7fbff 0%, #ffffff 55%);
  border-right: 1px solid #eef2f6;
}

.avatar-wrap {
  position: relative;
  width: 112px;
  height: 112px;
  margin: 0 auto;
  border-radius: 50%;
  box-shadow: 0 8px 24px rgba(26, 115, 232, 0.2);
}

.avatar-wrap :deep(.el-avatar) {
  border: 3px solid #fff;
}

.avatar-upload {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  overflow: hidden;
}

.avatar-upload :deep(.el-upload) {
  width: 100%;
  height: 100%;
  display: block;
}

.avatar-mask {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #fff;
  font-size: 12px;
  background: rgba(15, 39, 68, 0.55);
  opacity: 0;
  transition: opacity 0.2s ease;
  cursor: pointer;
}

.avatar-wrap:hover .avatar-mask {
  opacity: 1;
}

.name {
  margin: 18px 0 6px;
  font-size: 20px;
  color: #1f2d3d;
}

.account {
  margin: 0;
  color: #8a97ab;
  font-size: 13px;
}

.meta {
  display: flex;
  justify-content: center;
  gap: 8px;
  margin-top: 14px;
}

.tag {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.tag.soft {
  color: #5b6b82;
  background: #eef2f7;
}

.info-list {
  list-style: none;
  margin: 22px 0 0;
  padding: 0;
  text-align: left;
}

.info-list li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 8px;
  border-radius: 10px;
  background: #f5f8fd;
  color: #5b6b82;
  font-size: 13px;
}

.info-list .el-icon {
  color: var(--color-primary);
}

.right {
  flex: 1;
  min-width: 0;
  padding: 18px 28px 28px;
}

.profile-tabs :deep(.el-tabs__header) {
  margin-bottom: 18px;
}

.profile-tabs :deep(.el-tabs__item) {
  height: 44px;
  font-size: 15px;
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.panel-head {
  margin-bottom: 18px;
}

.panel-head h4 {
  margin: 0;
  font-size: 16px;
  color: #1f2d3d;
}

.panel-head p {
  margin: 6px 0 0;
  color: #8a97ab;
  font-size: 13px;
}

.profile-form {
  max-width: 520px;
}

.profile-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

@media (max-width: 900px) {
  .profile {
    flex-direction: column;
  }

  .left {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid #eef2f6;
  }
}
</style>
