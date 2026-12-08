<template>
  <!-- 学生个人中心：左右布局，左侧头像，右侧资料与密码 -->
  <div class="profile-page">
    <div class="profile-hero">
      <div class="hero-text">
        <h2>个人中心</h2>
        <p>维护学籍资料、头像与登录密码</p>
      </div>
      <div class="hero-badge">校园智能问答</div>
    </div>

    <div class="page-card profile">
      <!-- 左侧：头像与学籍摘要 -->
      <aside class="left">
        <div class="avatar-wrap">
          <el-avatar :size="112" :src="form.avatar || '/uploads/avatar/user1.png'" />
          <el-upload class="avatar-upload" :show-file-list="false" :http-request="doUpload" accept="image/*">
            <div class="avatar-mask">
              <el-icon :size="22"><Camera /></el-icon>
              <span>更换头像</span>
            </div>
          </el-upload>
        </div>
        <h3 class="name">{{ form.realName || '同学' }}</h3>
        <p class="account">学号 {{ form.username || '-' }}</p>
        <div class="meta">
          <span class="tag">学生</span>
          <span class="tag soft">{{ form.gender || '男' }}</span>
        </div>
        <ul class="info-list">
          <li>
            <el-icon><School /></el-icon>
            <span>{{ form.college || '未填写学院' }}</span>
          </li>
          <li>
            <el-icon><Reading /></el-icon>
            <span>{{ form.major || '未填写专业' }}</span>
          </li>
          <li>
            <el-icon><Collection /></el-icon>
            <span>{{ form.className || '未填写班级' }}</span>
          </li>
          <li>
            <el-icon><Phone /></el-icon>
            <span>{{ form.phone || '未填写手机号' }}</span>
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
              <h4>学籍资料</h4>
              <p>完善个人信息，便于校园服务精准识别</p>
            </div>
            <el-form :model="form" label-width="90px" class="profile-form" @submit.prevent>
              <el-row :gutter="16">
                <el-col :xs="24" :sm="12">
                  <el-form-item label="学号">
                    <el-input v-model="form.username" disabled />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item label="姓名">
                    <el-input v-model="form.realName" placeholder="请输入姓名" maxlength="32" />
                  </el-form-item>
                </el-col>
                <el-col :span="24">
                  <el-form-item label="性别">
                    <el-radio-group v-model="form.gender">
                      <el-radio value="男">男</el-radio>
                      <el-radio value="女">女</el-radio>
                    </el-radio-group>
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item label="学院">
                    <el-input v-model="form.college" placeholder="请输入学院" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item label="专业">
                    <el-input v-model="form.major" placeholder="请输入专业" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item label="班级">
                    <el-input v-model="form.className" placeholder="请输入班级" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :sm="12">
                  <el-form-item label="手机">
                    <el-input v-model="form.phone" placeholder="请输入手机号" />
                  </el-form-item>
                </el-col>
              </el-row>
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
            <el-form :model="pwd" label-width="90px" class="profile-form narrow" @submit.prevent>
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
          <el-tab-pane name="digital-human" lazy>
            <template #label>
              <span class="tab-label"><el-icon><MagicStick /></el-icon>3D数字人管理</span>
            </template>
            <div class="panel-head">
              <h4>3D数字人 · 郑小财</h4>
              <p>预览 3D 形象并调整语音播报设置（保存在本机浏览器，聊天页自动生效）</p>
            </div>
            <div class="dh-manage">
              <!-- 左：3D 形象实时预览（可拖拽环绕 / 滚轮缩放） -->
              <div class="dh-preview">
                <DigitalHuman3D
                  bare
                  state="idle"
                  status-text="预览中"
                />
                <p class="dh-preview-tip">拖拽可环绕查看 · 滚轮缩放</p>
              </div>

              <!-- 右：语音播报设置 -->
              <div class="dh-settings">
                <!-- 高品质语音（服务端合成）：不依赖浏览器语音包，置顶展示 -->
                <div class="set-row">
                  <div class="set-info">
                    <span class="set-label">高品质语音</span>
                    <span class="set-desc">服务端在线合成 · 龙安亲音色，口型随声音连续变化</span>
                  </div>
                  <el-switch v-model="speech.serverVoice.value" />
                </div>
                <template v-if="speech.supported.value">
                  <div class="set-row">
                    <div class="set-info">
                      <span class="set-label">语音播报</span>
                      <span class="set-desc">开启后，回答将以语音同步播报</span>
                    </div>
                    <el-switch v-model="speech.enabled.value" />
                  </div>
                  <div class="set-row col">
                    <span class="set-label">音色</span>
                    <el-select v-model="speech.voiceURI.value" placeholder="默认音色" clearable>
                      <el-option label="默认（优先本地甜美音色）" value="" />
                      <el-option
                        v-for="v in speech.voices.value" :key="v.uri" :value="v.uri"
                        :label="`${v.label}${v.local ? '（本地）' : '（在线）'}`"
                      />
                    </el-select>
                    <div v-if="voiceHint" class="set-hint warn">{{ voiceHint }}</div>
                  </div>
                  <div class="set-row">
                    <div class="set-info">
                      <span class="set-label">音调</span>
                      <span class="set-desc">{{ speech.pitch.value.toFixed(2) }}（偏高更卡通）</span>
                    </div>
                    <el-slider v-model="speech.pitch.value" :min="0.8" :max="1.6" :step="0.05" class="set-slider" />
                  </div>
                  <div class="set-row">
                    <div class="set-info">
                      <span class="set-label">语速</span>
                      <span class="set-desc">{{ speech.rate.value.toFixed(2) }}x</span>
                    </div>
                    <el-slider v-model="speech.rate.value" :min="0.8" :max="1.4" :step="0.05" class="set-slider" />
                  </div>
                </template>
                <el-alert
                  v-else
                  type="info" :closable="false"
                  title="当前浏览器不支持本地语音合成"
                  description="请使用 Chrome / Edge 浏览器体验语音播报功能"
                />
                <div class="set-note">
                  <el-icon><InfoFilled /></el-icon>
                  开启「高品质语音」时，音色/音调/语速仅对本地合成生效；服务不可用时自动切回本地合成。
                </div>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>
  </div>
</template>

<script setup>
/**
 * 学生个人中心页面
 * 功能：头像上传、学籍资料修改、密码修改、3D数字人管理（形象预览 + 语音设置）
 */
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getUserInfo, updateUserProfile, updateUserPassword, uploadUserAvatar } from '../../api'
import { useAuthStore } from '../../stores/auth'
import { useDigitalSpeech } from '../../composables/useDigitalSpeech'
import DigitalHuman3D from '../../components/DigitalHuman3D.vue'

const auth = useAuthStore()
const activeTab = ref('info')
const saving = ref(false)
const pwdSaving = ref(false)

/** 3D数字人语音设置（与聊天页共用同一份本地持久化设置） */
const speech = useDigitalSpeech()
const voiceHint = computed(() => {
  const vs = speech.voices.value || []
  if (!speech.supported.value) return ''
  if (!vs.length) return '未检测到中文语音包，播报可能无声。建议使用 Edge 浏览器'
  const picked = vs.find(v => v.uri === speech.voiceURI.value)
  if (picked && !picked.local) return '当前音色为在线合成（需访问境外服务器），网络受限时可能无声，建议改选带「本地」的音色'
  if (!vs.some(v => v.local)) return '当前仅有在线音色，网络受限时可能无声。建议使用 Edge 浏览器获得本地中文音色'
  return ''
})

/** 个人资料表单 */
const form = reactive({
  username: '',
  realName: '',
  gender: '男',
  college: '',
  major: '',
  className: '',
  phone: '',
  avatar: ''
})

/** 修改密码表单 */
const pwd = reactive({
  old_password: '',
  new_password: '',
  confirm_password: ''
})

/** 加载用户信息 */
const load = async () => {
  const res = await getUserInfo()
  Object.assign(form, res.data)
  if (!form.gender) form.gender = '男'
  auth.setUser(auth.userToken, res.data)
}

/** 保存个人资料 */
const saveProfile = async () => {
  if (!form.realName?.trim()) return ElMessage.warning('请填写姓名')
  saving.value = true
  try {
    const res = await updateUserProfile({
      real_name: form.realName,
      gender: form.gender,
      college: form.college,
      major: form.major,
      class_name: form.className,
      phone: form.phone
    })
    Object.assign(form, res.data)
    auth.setUser(auth.userToken, res.data)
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
    await updateUserPassword(pwd)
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
  const res = await uploadUserAvatar(file)
  form.avatar = res.data.avatar
  auth.setUser(auth.userToken, res.data.user)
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
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-radius: 14px;
  padding: 22px 28px;
  color: #fff;
  background:
    radial-gradient(circle at 90% 10%, rgba(255, 255, 255, 0.25), transparent 42%),
    linear-gradient(120deg, var(--brand-ink) 0%, var(--brand-blue) 70%, #3D7A55 130%);
  box-shadow: var(--shadow-2);
}

.hero-text h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
}

.hero-text p {
  margin: 8px 0 0;
  opacity: 0.9;
  font-size: 14px;
}

.hero-badge {
  flex-shrink: 0;
  padding: 8px 14px;
  border-radius: 999px;
  font-size: 13px;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.35);
}

.profile {
  display: flex;
  gap: 0;
  min-height: 520px;
  padding: 0;
  overflow: hidden;
}

.left {
  width: 280px;
  flex-shrink: 0;
  padding: 36px 24px 28px;
  text-align: center;
  background: linear-gradient(180deg, #f3f8ff 0%, #ffffff 58%);
  border-right: 1px solid #eef2f6;
}

.avatar-wrap {
  position: relative;
  width: 112px;
  height: 112px;
  margin: 0 auto;
  border-radius: 50%;
  box-shadow: 0 8px 24px rgba(26, 115, 232, 0.22);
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
  background: rgba(26, 115, 232, 0.62);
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
  word-break: break-all;
}

.info-list .el-icon {
  color: var(--color-primary);
  flex-shrink: 0;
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

.profile-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.profile-form.narrow {
  max-width: 480px;
}

/* ===== 3D数字人管理 ===== */
.dh-manage {
  display: flex;
  gap: 24px;
  align-items: stretch;
}

.dh-preview {
  position: relative;
  width: 300px;
  flex-shrink: 0;
  min-height: 400px;
  border-radius: 14px;
  border: 1px solid #cfe1f6;
  background: linear-gradient(180deg, #e9f2fc 0%, #f6f9fd 55%, #fbf6ec 100%);
  overflow: hidden;
}

.dh-preview-tip {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 10px;
  margin: 0;
  text-align: center;
  font-size: 11px;
  color: #7a93b8;
  pointer-events: none;
}

.dh-settings {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.set-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #f5f8fd;
}

.set-row.col {
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
}

.set-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 0 0 150px;
}

.set-row.col .set-label { margin-bottom: 2px; }

.set-label {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.set-desc {
  font-size: 12px;
  color: #8a97ab;
}

.set-slider { flex: 1; }

.set-hint {
  font-size: 12px;
  line-height: 1.4;
}

.set-hint.warn { color: #ba7517; }

.set-note {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  font-size: 12px;
  color: #8a97ab;
  line-height: 1.5;
  padding-top: 4px;
}

.set-note .el-icon {
  margin-top: 2px;
  color: var(--color-primary);
  flex-shrink: 0;
}

@media (max-width: 900px) {
  .dh-manage { flex-direction: column; }
  .dh-preview { width: 100%; min-height: 320px; }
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

  .profile-hero {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
