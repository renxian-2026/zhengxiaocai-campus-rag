<template>
  <div class="chat-page">
    <!-- ============ 左侧：会话抽屉（可折叠 / 可搜索 / 按时间分组） ============ -->
    <aside class="side" :class="{ collapsed: sideCollapsed }">
      <div class="side-top">
        <el-button
          v-if="!sideCollapsed"
          type="primary"
          class="new-btn"
          @click="newSession"
        >
          <el-icon class="btn-icon"><Plus /></el-icon>
          新建会话
        </el-button>
        <el-button
          v-else
          type="primary"
          class="new-btn icon-only"
          circle
          title="新建会话"
          @click="newSession"
        ><el-icon><Plus /></el-icon></el-button>

        <el-button
          class="collapse-btn"
          text
          circle
          :title="sideCollapsed ? '展开会话列表' : '收起会话列表'"
          @click="toggleSide"
        >
          <el-icon><ArrowLeft v-if="!sideCollapsed" /><ArrowRight v-else /></el-icon>
        </el-button>
      </div>

      <el-input
        v-if="!sideCollapsed"
        v-model="sessKeyword"
        size="small"
        placeholder="搜索会话"
        prefix-icon="Search"
        clearable
        class="sess-search"
      />

      <div class="side-scroll">
        <div v-if="!sessions.length" class="sess-empty">
          <template v-if="!sideCollapsed">暂无会话，点击上方新建</template>
        </div>
        <div v-else-if="!groupedSessions.length" class="sess-empty">
          <template v-if="!sideCollapsed">没有匹配的会话</template>
        </div>

        <template v-for="g in groupedSessions" :key="g.label">
          <div v-if="!sideCollapsed" class="side-label">{{ g.label }}</div>
          <div
            v-for="s in g.items"
            :key="s.id"
            class="sess"
            :class="{ active: s.id === sessionId }"
            :title="fullTitle(s)"
            @click="openSession(s.id)"
          >
            <div class="sess-avatar">{{ shortTitle(s) }}</div>
            <div v-if="!sideCollapsed" class="sess-main">
              <div class="sess-title">{{ displayTitle(s) }}</div>
              <div class="sess-meta">{{ formatSessTime(s.updateTime || s.createTime) }}</div>
            </div>
            <el-icon v-if="!sideCollapsed" class="sess-del" @click.stop="removeSession(s.id)"><Delete /></el-icon>
          </div>
        </template>
      </div>

      <!-- 数字人显示方式：侧栏 / 悬浮球 / 隐藏 -->
      <div class="dh-mode">
        <template v-if="!sideCollapsed">
          <span class="dh-mode-label">郑小财</span>
          <el-radio-group v-model="dhMode" size="small" @change="onDhModeChange">
            <el-radio-button value="docked">侧栏</el-radio-button>
            <el-radio-button value="float">悬浮</el-radio-button>
            <el-radio-button value="hidden">隐藏</el-radio-button>
          </el-radio-group>
        </template>
        <el-button
          v-else
          text
          circle
          :title="`郑小财：${dhModeText}`"
          @click="cycleDhMode"
        ><el-icon><MagicStick /></el-icon></el-button>
      </div>
    </aside>

    <!-- ============ 中间：弹性对话主区 ============ -->
    <section class="board">
      <div class="msgs" ref="box">
        <!-- 无消息时展示欢迎引导 -->
        <div v-if="!messages.length" class="welcome">
          <div class="welcome-ip">
            <img class="welcome-logo" src="/digital-human/zhengcai_logo.png" alt="郑小财 Logo" draggable="false" />
          </div>
          <h2 class="welcome-title">你好，我是郑小财</h2>
          <p class="welcome-desc">可以问我图书馆、宿舍、教务、校园卡等常见问题，我会结合知识库为你解答。</p>

          <div class="welcome-groups">
            <div class="wgroup" v-for="g in suggestGroups" :key="g.label">
              <div class="wgroup-label">{{ g.label }}</div>
              <div class="wgroup-chips">
                <button
                  v-for="q in g.items"
                  :key="q"
                  type="button"
                  class="tip-chip"
                  @click="useSuggest(q)"
                >{{ q }}</button>
              </div>
            </div>
          </div>
        </div>

        <div v-for="m in messages" :key="m.id || m._tmp" :class="['msg-row', m.role]">
          <!-- AI 头像（左侧） -->
          <div v-if="m.role === 'assistant'" class="avatar ai-avatar" title="郑小财">
            <img src="/digital-human/zhengcai_avatar.png" alt="郑小财" draggable="false" />
          </div>

          <div class="bubble">
            <!-- 联网搜索提示（知识库未命中时兜底） -->
            <div v-if="m.role === 'assistant' && m.notice && !m.content" class="search-notice">
              <span class="tag-web">联网</span>{{ m.notice }}
            </div>
            <!-- AI 等待回答时的骨架提示 -->
            <div v-if="m.role === 'assistant' && !m.content && asking && !m.notice" class="content loading-content">
              <div class="skel-line w80"></div>
              <div class="skel-line w60"></div>
              <div class="loading-tip">
                <span class="loading-text">正在思考中</span>
                <span class="dot-pulse"><i></i><i></i><i></i></span>
              </div>
            </div>
            <div v-else-if="m.content" class="content md-body" v-html="renderMd(m.content)"></div>

            <!-- 回答完成后再展示来源与反馈，避免等待过程中提前露出 -->
            <template v-if="m.role === 'assistant' && m.content">
              <!-- 来源卡片：知识库（相关度进度条）/ 联网（可点击链接） -->
              <div v-if="m.sources?.length" class="sources">
                <div class="sources-head">
                  <span>参考来源</span>
                  <span class="sources-count">{{ m.sources.length }}</span>
                </div>
                <div
                  v-for="(s, i) in m.sources"
                  :key="i"
                  class="source-card"
                  :class="{ web: s.fromWeb }"
                >
                  <span class="src-dot"></span>
                  <div class="src-main">
                    <div class="src-name">
                      <a v-if="s.fromWeb" :href="s.url" target="_blank" rel="noopener">{{ s.fileName }}</a>
                      <template v-else>{{ s.fileName }}</template>
                      <span class="src-tag">{{ s.fromWeb ? '联网' : '知识库' }}</span>
                    </div>
                    <div v-if="!s.fromWeb && s.score != null" class="src-bar">
                      <i :style="{ width: scoreWidth(s.score) }"></i>
                    </div>
                    <div class="src-snippet">{{ s.content }}</div>
                  </div>
                </div>
              </div>

              <div class="fb" v-if="m.id">
                <button type="button" class="fb-btn like" @click="openFb(m.id, 'like')">
                  <svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true">
                    <path fill="currentColor" d="M2 21h4V9H2v12zm20-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L13.17 1 6.59 7.59C6.22 7.95 6 8.45 6 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z"/>
                  </svg>
                  <span>点赞</span>
                </button>
                <button type="button" class="fb-btn dislike" @click="openFb(m.id, 'dislike')">
                  <svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true">
                    <path fill="currentColor" d="M22 3h-4v12h4V3zM2.17 11.12C2.06 11.35 2 11.6 2 11.86v2c0 1.1.9 2 2 2h6.31l-.95 4.57-.03.32c0 .41.17.79.44 1.06L10.83 23l6.59-6.59c.36-.36.58-.86.58-1.41V5c0-1.1-.9-2-2-2H7c-.83 0-1.54.5-1.84 1.22l-3 7z"/>
                  </svg>
                  <span>点踩</span>
                </button>
                <button type="button" class="fb-btn" @click="copyText(m.content)">
                  <svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true">
                    <path fill="currentColor" d="M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z"/>
                  </svg>
                  <span>复制</span>
                </button>
              </div>
            </template>
          </div>

          <!-- 学生头像（右侧） -->
          <div v-if="m.role === 'user'" class="avatar user-avatar" title="我">
            <el-avatar :size="40" :src="userAvatar" />
          </div>
        </div>
      </div>

      <div class="input" :class="{ 'orb-gap': dhMode === 'float' }">
        <el-input
          v-model="question"
          type="textarea"
          :rows="2"
          :placeholder="asrListening ? '正在聆听，请说话…' : '请输入校园相关问题，例如：图书馆几点开门？（Enter / Shift+Enter 发送）'"
          @keydown="onInputKeydown"
        />
        <!-- 语音输入按钮（浏览器支持时显示；再点一次结束识别） -->
        <el-button
          v-if="asrSupported"
          class="mic-btn"
          :class="{ listening: asrListening }"
          :type="asrListening ? 'danger' : 'default'"
          circle
          :title="asrListening ? '结束语音输入' : '语音输入（点击后说话）'"
          @click="toggleVoiceInput"
        >
          <svg viewBox="0 0 24 24" width="17" height="17" aria-hidden="true">
            <path fill="currentColor" d="M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zm5-3a5 5 0 0 1-10 0H5a7 7 0 0 0 6 6.92V21h2v-3.08A7 7 0 0 0 19 11h-2z"/>
          </svg>
        </el-button>
        <!-- 生成中可变身「停止」 -->
        <el-button v-if="asking" type="danger" plain @click="stopAsk">停止生成</el-button>
        <el-button v-else type="primary" :disabled="!question.trim()" @click="ask">发送</el-button>
      </div>
    </section>

    <!-- ============ 右侧：数字人（侧栏态） ============ -->
    <aside v-if="dhMode === 'docked'" class="dh-col">
      <DigitalHuman v-bind="dhProps" @stop="speechStop" @replay="replayAnswer" />
    </aside>

    <!-- ============ 数字人（悬浮球态：只显示完整人物形象） ============ -->
    <template v-if="dhMode === 'float'">
      <transition name="pop">
        <div v-if="dhFloatOpen" class="dh-float-panel">
          <button class="float-close" title="收起" @click="dhFloatOpen = false">×</button>
          <DigitalHuman v-bind="dhProps" @stop="speechStop" @replay="replayAnswer" />
        </div>
      </transition>
      <!-- 悬浮球：圆形窗口内只显示 3D 人物全身，无名称/状态/控制台；可拖动移动位置 -->
      <button
        v-if="!dhFloatOpen"
        class="dh-orb"
        :class="dhState"
        :style="orbStyle"
        title="唤醒郑小财（可拖动）"
        @pointerdown="onOrbPointerDown"
      >
        <DigitalHuman
          v-bind="dhProps"
          bare
          @stop="speechStop"
          @replay="replayAnswer"
        />
      </button>
    </template>

    <!-- 反馈说明弹窗：点赞 / 点踩时可填写说明 -->
    <el-dialog
      v-model="fbVisible"
      :title="fbType === 'like' ? '点赞反馈' : '点踩反馈'"
      width="420px"
      destroy-on-close
      @closed="resetFb"
    >
      <el-input
        v-model="fbContent"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        :placeholder="fbType === 'like' ? '可选：写出觉得有用的地方，例如「回答准确」' : '可选：写出不满意的地方，便于我们改进'"
      />
      <template #footer>
        <el-button @click="fbVisible = false">取消</el-button>
        <el-button type="primary" :loading="fbSubmitting" @click="submitFb">提交反馈</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchSessions, createSession, deleteSession, fetchMessages, sendFeedback } from '../../api'
import { useAuthStore } from '../../stores/auth'
import DigitalHuman from '../../components/DigitalHuman3D.vue'
import { useDigitalSpeech } from '../../composables/useDigitalSpeech'
import { useSpeechInput } from '../../composables/useSpeechInput'
import { marked } from 'marked'

const auth = useAuthStore()
/** 学生头像地址 */
const userAvatar = computed(() => auth.userUser?.avatar || '/uploads/avatar/user1.png')

const sessions = ref([])
const sessionId = ref(null)
const messages = ref([])
const sessionCache = new Map()
const question = ref('')
const asking = ref(false)
const box = ref()

/* ==================== 左侧会话抽屉 ==================== */

const SIDE_KEY = 'chatSideCollapsed'
/** 是否折叠为图标条 */
const sideCollapsed = ref(false)
/** 用户是否手动设置过（手动后不再随窗口宽度自动切换） */
let sideUserSet = false
const sessKeyword = ref('')

const toggleSide = () => {
  sideCollapsed.value = !sideCollapsed.value
  sideUserSet = true
  try { localStorage.setItem(SIDE_KEY, sideCollapsed.value ? '1' : '0') } catch (e) { /* 忽略 */ }
}

/** 会话完整标题（用于悬停提示） */
const fullTitle = (s) => {
  const raw = (s?.title || '').trim()
  if (!raw || raw === '新的会话') return '新会话'
  return raw
}
/** 会话标题展示：过长截断，空标题回退为新会话 */
const displayTitle = (s) => {
  const raw = fullTitle(s)
  return raw.length > 16 ? `${raw.slice(0, 16)}…` : raw
}
/** 折叠态头像：取标题首字 */
const shortTitle = (s) => fullTitle(s).slice(0, 1)

/** 会话时间展示：优先相对时间，否则显示完整日期时间 */
const formatSessTime = (timeStr) => {
  if (!timeStr) return ''
  const t = new Date(String(timeStr).replace(/-/g, '/'))
  if (Number.isNaN(t.getTime())) return timeStr
  const now = new Date()
  const sameDay = t.toDateString() === now.toDateString()
  const pad = (n) => String(n).padStart(2, '0')
  const hm = `${pad(t.getHours())}:${pad(t.getMinutes())}`
  if (sameDay) return `今天 ${hm}`
  const yesterday = new Date(now)
  yesterday.setDate(now.getDate() - 1)
  if (t.toDateString() === yesterday.toDateString()) return `昨天 ${hm}`
  return `${t.getFullYear()}-${pad(t.getMonth() + 1)}-${pad(t.getDate())} ${hm}`
}

/** 搜索过滤 */
const filteredSessions = computed(() => {
  const kw = sessKeyword.value.trim().toLowerCase()
  if (!kw) return sessions.value
  return sessions.value.filter((s) => fullTitle(s).toLowerCase().includes(kw))
})

/** 按「今天 / 本周 / 更早」分组 */
const groupedSessions = computed(() => {
  const now = new Date()
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const weekAgo = startOfToday - 6 * 86400000
  const groups = [
    { label: '今天', items: [] },
    { label: '本周', items: [] },
    { label: '更早', items: [] }
  ]
  for (const s of filteredSessions.value) {
    const t = new Date(String(s.updateTime || s.createTime || '').replace(/-/g, '/')).getTime()
    if (Number.isNaN(t) || t >= startOfToday) groups[0].items.push(s)
    else if (t >= weekAgo) groups[1].items.push(s)
    else groups[2].items.push(s)
  }
  return groups.filter((g) => g.items.length)
})

/** 欢迎区推荐问题：按维度分组，便于新生快速上手 */
const suggestGroups = [
  { label: '图书馆', items: ['图书馆几点开门？', '图书馆一次能借几本书？'] },
  { label: '生活服务', items: ['宿舍报修电话是多少？'] },
  { label: '校园卡', items: ['校园卡丢了怎么补办？'] },
  { label: '教务', items: ['怎么查询课表？'] }
]

/** 点击推荐问题后直接提问 */
const useSuggest = (q) => {
  question.value = q
  ask()
}

const loadSessions = async () => { sessions.value = (await fetchSessions()).data }
const openSession = async (id) => {
  resetDh()
  // 切走前缓存当前会话的运行时状态（含流式中的 assistant 气泡与 asking 状态）
  if (sessionId.value && sessionId.value !== id) {
    sessionCache.set(sessionId.value, { messages: messages.value, asking: asking.value })
  }
  sessionId.value = id
  if (sessionCache.has(id)) {
    // 切回来：从缓存恢复，流式 assistant 引用不变，后台 SSE 继续更新即可实时显示
    const c = sessionCache.get(id)
    messages.value = c.messages
    asking.value = c.asking
  } else {
    messages.value = (await fetchMessages(id)).data
    asking.value = false
  }
  scroll()
}
const newSession = async () => {
  resetDh()
  const res = await createSession()
  await loadSessions()
  openSession(res.data.id)
}
const removeSession = async (id) => {
  await deleteSession(id)
  sessionCache.delete(id)
  if (sessionId.value === id) { sessionId.value = null; messages.value = []; resetDh() }
  loadSessions()
}
const scroll = () => nextTick(() => { if (box.value) box.value.scrollTop = box.value.scrollHeight })

/* ==================== 数字人（郑小财）显示方式 ==================== */

const DH_KEY = 'chatDhMode'
/** docked 侧栏 / float 悬浮球 / hidden 隐藏 */
const dhMode = ref('docked')
const dhFloatOpen = ref(false)
let dhUserSet = false

const dhModeText = computed(() => ({ docked: '侧栏', float: '悬浮球', hidden: '已隐藏' }[dhMode.value] || '侧栏'))

/** 按窗口宽度挑选默认呈现方式 */
const pickDhMode = (w) => (w >= 1440 ? 'docked' : (w >= 1080 ? 'float' : 'hidden'))
const onDhModeChange = () => {
  dhUserSet = true
  if (dhMode.value !== 'float') dhFloatOpen.value = false
  try { localStorage.setItem(DH_KEY, dhMode.value) } catch (e) { /* 忽略 */ }
}
/** 折叠态下循环切换 */
const cycleDhMode = () => {
  const order = ['docked', 'float', 'hidden']
  dhMode.value = order[(order.indexOf(dhMode.value) + 1) % order.length]
  onDhModeChange()
}

/* ---------- 悬浮球拖动移动 ---------- */

const ORB_POS_KEY = 'chatOrbPos'
/** 悬浮球位置（null = 默认右下角）；拖动后持久化 */
const orbPos = ref(null)
try {
  const saved = localStorage.getItem(ORB_POS_KEY)
  if (saved) {
    const p = JSON.parse(saved)
    if (typeof p.x === 'number' && typeof p.y === 'number') orbPos.value = p
  }
} catch (e) { /* 忽略 */ }

/** 悬浮球尺寸（与 CSS 保持一致） */
const ORB_W = 132
const ORB_H = 168

const orbStyle = computed(() => orbPos.value
  ? { right: 'auto', bottom: 'auto', left: orbPos.value.x + 'px', top: orbPos.value.y + 'px' }
  : {})

/** 拖动状态 */
let orbDrag = null

const onOrbPointerDown = (e) => {
  const btn = e.currentTarget
  const rect = btn.getBoundingClientRect()
  orbDrag = { sx: e.clientX, sy: e.clientY, ox: rect.left, oy: rect.top, moved: false }
  window.addEventListener('pointermove', onOrbPointerMove)
  window.addEventListener('pointerup', onOrbPointerUp, { once: true })
  e.preventDefault()
}

const onOrbPointerMove = (e) => {
  if (!orbDrag) return
  const dx = e.clientX - orbDrag.sx
  const dy = e.clientY - orbDrag.sy
  if (!orbDrag.moved && Math.abs(dx) < 5 && Math.abs(dy) < 5) return
  orbDrag.moved = true
  const x = Math.min(Math.max(0, orbDrag.ox + dx), window.innerWidth - ORB_W)
  const y = Math.min(Math.max(0, orbDrag.oy + dy), window.innerHeight - ORB_H)
  orbPos.value = { x, y }
}

const onOrbPointerUp = () => {
  window.removeEventListener('pointermove', onOrbPointerMove)
  const moved = orbDrag && orbDrag.moved
  orbDrag = null
  if (orbPos.value) {
    try { localStorage.setItem(ORB_POS_KEY, JSON.stringify(orbPos.value)) } catch (e) { /* 忽略 */ }
  }
  // 未拖动（轻点）→ 展开/收起悬浮面板
  if (!moved) dhFloatOpen.value = true
}

/* ==================== 数字人动作状态 ==================== */

/** 数字人动作状态：idle | thinking | speaking | happy | confused | wave | listening */
const dhState = ref('idle')
/** 数字人状态文案 */
const dhStatus = ref('待机中，随时问我')

const {
  speaking: speechSpeaking,
  mouthLevel,
  feed: speechFeed,
  finish: speechFinish,
  speak: speechSpeak,
  stop: speechStop,
  onDrained,
  onTtsError
} = useDigitalSpeech()

/** 播报失败提示（在线音色连不上境外合成服务等）——每次回答只提示一次并给出建议 */
onTtsError((kind) => {
  const tips = {
    server: '高品质语音服务暂时不可用，已自动切换为浏览器本地合成',
    network: '当前音色为在线合成，需要访问境外服务器，网络受限导致播报失败。请到「个人中心 → 3D数字人管理」改选带「本地」的音色（如 Microsoft 开头）',
    'synthesis-failed': '播报合成失败，建议到「个人中心 → 3D数字人管理」改选带「本地」的音色后重试',
    'not-allowed': '浏览器拦截了自动播报，请先点击页面任意位置后再试',
    'audio-busy': '音频设备被其他程序占用，播报被跳过'
  }
  ElMessage.warning(tips[kind] || '语音播报失败，请到「个人中心 → 3D数字人管理」更换音色后重试')
})

/** 传给数字人组件的公共 props（侧栏态与悬浮态复用） */
const dhProps = computed(() => ({
  state: dhState.value,
  mouth: mouthLevel.value,
  statusText: dhStatus.value,
  speechSpeaking: speechSpeaking.value,
  canReplay: !!lastAnswer.value
}))

/** 回答完成后的情绪（在语音队列排空时切入） */
let pendingEmotion = 'happy'
/** 情绪回落定时器 */
let settleTimer = null

/** 根据回答内容分析数字人情绪 */
const analyzeEmotion = (text) => {
  if (/暂未收录|没有找到|抱歉|无法回答|无法提供|建议您咨询|查阅学校官网/.test(text)) return 'confused'
  return 'happy'
}

/** 语音队列排空：切入结果情绪，2.6s 后回落待机（话术依据方案 3.6 语言设定） */
onDrained(() => {
  dhState.value = pendingEmotion
  dhStatus.value = pendingEmotion === 'confused' ? '这个我得再查查资料' : '回答完成啦，蒸蒸向上！'
  clearTimeout(settleTimer)
  settleTimer = setTimeout(() => {
    if (dhState.value === pendingEmotion) {
      dhState.value = 'idle'
      dhStatus.value = '待机中，随时问我'
    }
  }, 2600)
})

/* ==================== 语音输入（ASR） ==================== */

const {
  supported: asrSupported,
  listening: asrListening,
  start: asrStart,
  stop: asrStop,
  cancel: asrCancel,
  onInterim: asrOnInterim,
  onFinal: asrOnFinal,
  onError: asrOnError
} = useSpeechInput()

/** 点击麦克风：开始 / 结束语音输入 */
const toggleVoiceInput = () => {
  if (asrListening.value) { asrStop(); return }
  if (asking.value) return
  speechStop() // 停掉播报，避免麦克风收录自己的声音
  clearTimeout(settleTimer)
  if (asrStart()) {
    dhState.value = 'listening'
    dhStatus.value = '正在聆听，请说话…'
  }
}

// 边说边出字：临时识别文本实时填入输入框
asrOnInterim((text) => { question.value = text })
// 识别完成：自动发送给郑小财
asrOnFinal((text) => {
  question.value = text
  ask()
})
// 识别失败：提示并复位数字人
asrOnError((tip) => {
  ElMessage.warning(tip)
  dhState.value = 'idle'
  dhStatus.value = '待机中，随时问我'
})

/** 数字人复位（切换/删除会话、重新提问时调用） */
const resetDh = () => {
  asrCancel()
  speechStop()
  clearTimeout(settleTimer)
  dhState.value = 'idle'
  dhStatus.value = '待机中，随时问我'
}

/** 提取最近一条 AI 回答（用于重播） */
const lastAnswer = computed(() => {
  for (let i = messages.value.length - 1; i >= 0; i--) {
    const m = messages.value[i]
    if (m.role === 'assistant' && m.content) return m.content
  }
  return ''
})

/**
 * 展示前清洗：把模型偶尔输出的 Markdown 记号规整为干净纯文本。
 * 与系统提示词「禁止 Markdown」互为兜底，保留列表层次但去掉符号本身。
 */
const cleanText = (text) => String(text)
  // 代码围栏：去掉围栏保留代码内容
  .replace(/```[\w-]*\n?/g, '')
  // 粗体 / 斜体 / 删除线
  .replace(/\*\*(.+?)\*\*/gs, '$1')
  .replace(/__(.+?)__/gs, '$1')
  .replace(/~~(.+?)~~/gs, '$1')
  .replace(/(?<![*\w])\*([^*\n]+)\*(?!\*)/g, '$1')
  // 行内代码
  .replace(/`([^`\n]*)`/g, '$1')
  // 标题号
  .replace(/^#{1,6}\s*/gm, '')
  // 无序列表 → 圆点（保留缩进，转成可读的纯文本层级）
  .replace(/^([ \t]*)[-*+]\s+/gm, '$1· ')
  // 引用符
  .replace(/^([ \t]*)>\s?/gm, '$1')
  // 链接 [文本](url) → 文本
  .replace(/\[([^\]]+)\]\([^)\s]*\)/g, '$1')
  // 分割线
  .replace(/^[ \t]*[-*_]{3,}[ \t]*$/gm, '')
  // 压缩多余空行
  .replace(/\n{3,}/g, '\n\n')
  .trim()

marked.setOptions({ breaks: true, gfm: true })
const renderMd = (text) => {
  if (!text) return ''
  const html = marked.parse(String(text))
  return html
    .replace(/<script[\s\S]*?<\/script>/gi, '')
    .replace(/\son\w+="[^"]*"/gi, '')
    .replace(/\son\w+='[^']*'/gi, '')
}

/** 朗读前清洗文本：去链接与 Markdown 记号，避免读出符号 */
const ttsClean = (text) => String(text)
  .replace(/https?:\/\/\S+/g, '这个网址')
  .replace(/[*#`>|]/g, '')
  .replace(/-{2,}/g, '')
  .replace(/\s{2,}/g, ' ')
  .trim()

/** 来源相关度进度条宽度 */
const scoreWidth = (score) => {
  const n = Number(score)
  if (Number.isNaN(n)) return '0%'
  const pct = n <= 1 ? n * 100 : n
  return `${Math.max(4, Math.min(100, Math.round(pct)))}%`
}

/** 复制回答内容 */
const copyText = async (text) => {
  try {
    await navigator.clipboard.writeText(cleanText(text))
    ElMessage.success('已复制到剪贴板')
  } catch (e) {
    ElMessage.warning('复制失败，请手动选择文本复制')
  }
}

/** 重播最近一条回答 */
const replayAnswer = () => {
  if (!lastAnswer.value) return
  dhState.value = 'speaking'
  dhStatus.value = '正在为你讲解…'
  pendingEmotion = analyzeEmotion(lastAnswer.value)
  speechSpeak(ttsClean(lastAnswer.value))
}

onMounted(() => {
  // 恢复用户上次的偏好，否则按窗口宽度自适应
  try {
    const s = localStorage.getItem(SIDE_KEY)
    if (s === '0' || s === '1') { sideCollapsed.value = s === '1'; sideUserSet = true }
    else sideCollapsed.value = window.innerWidth < 1280
    const d = localStorage.getItem(DH_KEY)
    if (d === 'docked' || d === 'float' || d === 'hidden') { dhMode.value = d; dhUserSet = true }
    else dhMode.value = pickDhMode(window.innerWidth)
  } catch (e) {
    sideCollapsed.value = window.innerWidth < 1280
    dhMode.value = pickDhMode(window.innerWidth)
  }
  window.addEventListener('resize', onResize)

  // 开场打招呼（仅动作，无语音——浏览器要求语音必须由用户交互触发）
  dhState.value = 'wave'
  dhStatus.value = '你好呀，我是郑小财'
  setTimeout(() => {
    if (dhState.value === 'wave') {
      dhState.value = 'idle'
      dhStatus.value = '待机中，随时问我'
    }
  }, 2400)
})

const onResize = () => {
  const w = window.innerWidth
  if (!sideUserSet) sideCollapsed.value = w < 1280
  if (!dhUserSet) dhMode.value = pickDhMode(w)
}

onUnmounted(() => {
  asrCancel()
  speechStop()
  clearTimeout(settleTimer)
  stopAsk()
  window.removeEventListener('resize', onResize)
})

/** 反馈弹窗状态 */
const fbVisible = ref(false)
const fbSubmitting = ref(false)
const fbMessageId = ref(null)
const fbType = ref('like')
const fbContent = ref('')

/** 打开反馈弹窗 */
const openFb = (messageId, type) => {
  fbMessageId.value = messageId
  fbType.value = type
  fbContent.value = ''
  fbVisible.value = true
}

/** 关闭后重置弹窗状态 */
const resetFb = () => {
  fbMessageId.value = null
  fbContent.value = ''
  fbSubmitting.value = false
}

/** 提交点赞 / 点踩及反馈说明 */
const submitFb = async () => {
  if (!fbMessageId.value || fbSubmitting.value) return
  fbSubmitting.value = true
  try {
    await sendFeedback({
      message_id: fbMessageId.value,
      feedback_type: fbType.value,
      content: fbContent.value.trim()
    })
    ElMessage.success('已记录反馈')
    fbVisible.value = false
  } finally {
    fbSubmitting.value = false
  }
}

/** 输入框按键：Enter / Shift+Enter / Ctrl+Enter 均直接发送（阻止换行） */
const onInputKeydown = (e) => {
  if (e.key === 'Enter') {
    e.preventDefault()
    ask()
  }
}

/* ==================== 流式问答 ==================== */

/** 当前流式请求的控制器，用于「停止生成」 */
let abortController = null

/** 停止生成：中断 SSE 流，保留已生成的内容 */
const stopAsk = () => {
  if (abortController) {
    try { abortController.abort() } catch (e) { /* 忽略 */ }
    abortController = null
  }
}

/** 发送问题并流式接收 AI 回答 */
const ask = async () => {
  const q = question.value.trim()
  if (!q || asking.value) return
  if (asrListening.value) asrCancel() // 语音聆听中手动发送：先取消识别
  asking.value = true
  let askSid = sessionId.value
  messages.value.push({ _tmp: Date.now(), role: 'user', content: q })
  const assistant = { _tmp: Date.now() + 1, role: 'assistant', content: '', sources: [] }
  messages.value.push(assistant)
  question.value = ''
  scroll()

  // 数字人：进入思考状态，停掉上一段播报
  speechStop()
  clearTimeout(settleTimer)
  dhState.value = 'thinking'
  dhStatus.value = '正在思考…'
  let firstDelta = true

  abortController = new AbortController()
  try {
    const token = localStorage.getItem('userToken')
    const res = await fetch('/api/v1/chat/ask', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ question: q, session_id: sessionId.value }),
      signal: abortController.signal
    })
    // 后端返回非 2xx（401 未登录 / 500 异常）时给出明确提示，不再静默留空气泡
    if (!res.ok) {
      throw new Error(`HTTP ${res.status}`)
    }
    // 关键兜底：后端抛异常时实际返回的是 HTTP 200 + application/json 的
    // {code,msg} 普通响应（不是 SSE），若仍按 SSE 解析会一个事件都取不到，
    // 导致气泡永久停留在「正在思考…」、数字人也不播报（表现为「没有反应」）。
    // 此处按 Content-Type 显式识别，把后端 msg 直接抛给用户。
    const ctype = res.headers.get('content-type') || ''
    if (!ctype.includes('text/event-stream')) {
      const raw = await res.text()
      let msg = `服务异常（HTTP ${res.status}）`
      try {
        const j = JSON.parse(raw)
        msg = j.msg || j.message || msg
      } catch (e) { /* 非 JSON 原文，沿用默认提示 */ }
      throw new Error(msg)
    }
    const reader = res.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      const parts = buffer.split('\n\n')
      buffer = parts.pop()
      for (const part of parts) {
        const line = part.trim()
        if (!line.startsWith('data:')) continue
        const data = JSON.parse(line.slice(5).trim())
        if (data.type === 'session') {
          sessionId.value = data.sessionId
          askSid = data.sessionId
          assistant.sources = data.sources || []
          loadSessions()
        } else if (data.type === 'notice') {
          assistant.notice = data.content || ''
          dhStatus.value = '正在联网搜索资料…'
        } else if (data.type === 'delta') {
          if (firstDelta) {
            firstDelta = false
            dhState.value = 'speaking'
            dhStatus.value = '正在为你讲解…'
          }
          assistant.content += data.content || ''
          // 文字流同步喂给语音引擎逐句播报；语音引擎异常不得影响文字回答
          try { speechFeed(data.content) } catch (e) { console.warn('[chat] 语音播报异常:', e) }
          scroll()
        } else if (data.type === 'done') {
          assistant.id = data.messageId
          assistant.content = data.content
          assistant.notice = ''
          pendingEmotion = analyzeEmotion(data.content || '')
          // 冲刷残余文本，队列排空后自动切入结果情绪（同样做异常隔离）
          try { speechFinish() } catch (e) { console.warn('[chat] 语音播报异常:', e) }
          if (firstDelta) {
            // 没有任何增量（异常空回答）：直接落情绪
            firstDelta = false
            dhState.value = pendingEmotion
          }
        } else if (data.type === 'error') {
          assistant.content = data.content || '回答失败'
          assistant.notice = ''
          speechStop()
          dhState.value = 'confused'
          dhStatus.value = '出了点问题，稍后再试'
        }
      }
    }
    // 流正常结束但没有任何内容落地（后端空响应 / 事件类型未识别）→ 显式提示，
    // 避免留下空气泡、数字人一直停在「正在思考…」
    if (!assistant.content && !assistant.notice) {
      assistant.content = '回答失败：服务未返回有效内容，请稍后重试（若持续出现，请检查后端与模型密钥）'
      speechStop()
      dhState.value = 'confused'
      dhStatus.value = '出了点问题，稍后再试'
    }
  } catch (e) {
    console.error('[chat] 问答请求失败:', e)
    speechStop()
    if (e.name === 'AbortError') {
      // 用户主动停止：保留已生成内容，未生成则给出提示
      if (!assistant.content) assistant.content = '（已停止生成）'
      dhState.value = 'idle'
      dhStatus.value = '已停止生成'
    } else {
      assistant.content = assistant.content || `回答失败：${e.message || '网络异常'}，请稍后重试`
      dhState.value = 'confused'
      dhStatus.value = '网络异常，稍后再试'
    }
  } finally {
    asking.value = false
    if (askSid) {
      const c = sessionCache.get(askSid)
      if (c) c.asking = false
    }
    abortController = null
  }
}
loadSessions()
</script>

<style scoped>
.chat-page {
  display: flex;
  height: 100%;
  min-height: 0;
  gap: var(--space-3);
}

/* ---------------- 左侧会话抽屉 ---------------- */
.side {
  width: 246px;
  flex-shrink: 0;
  background: var(--bg-card);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-1);
  padding: 10px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  transition: width .18s ease;
}
.side.collapsed { width: 60px; padding: 10px 8px; }

.side-top {
  display: flex;
  align-items: center;
  gap: 6px;
}
.new-btn { flex: 1; }
.new-btn.icon-only { width: 36px; flex: none; }
.collapse-btn { flex-shrink: 0; color: var(--font-secondary); }
.btn-icon { margin-right: 4px; vertical-align: middle; }

.sess-search { margin-top: 10px; }

.side-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
  margin-top: 6px;
}

.side-label {
  margin: 12px 4px 4px;
  font-size: 12px;
  color: var(--font-placeholder);
  letter-spacing: .5px;
}
.sess-empty {
  padding: 20px 8px;
  font-size: 13px;
  color: var(--font-placeholder);
  text-align: center;
}
.sess {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 8px 8px;
  border-radius: var(--radius-md);
  cursor: pointer;
  margin-top: 4px;
  transition: background .15s ease;
}
.sess.collapsed-item { justify-content: center; }
.sess.active, .sess:hover { background: var(--color-primary-soft); }.sess-avatar {
  width: 28px; height: 28px;
  flex-shrink: 0;
  border-radius: var(--radius-sm);
  background: var(--bg-muted);
  color: var(--font-secondary);
  font-size: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
}
.sess.active .sess-avatar { background: var(--color-primary); color: #fff; }
.sess-main { min-width: 0; flex: 1; }
.sess-title {
  font-size: 13.5px;
  color: var(--font-body);
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.sess.active .sess-title { color: var(--color-primary); font-weight: 600; }
.sess-meta { margin-top: 2px; font-size: 11.5px; color: var(--font-placeholder); }
.sess-del { flex-shrink: 0; color: var(--font-placeholder); font-size: 15px; }
.sess-del:hover { color: var(--color-danger); }

/* 数字人显示方式切换 */
.dh-mode {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--border-color-light);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex-wrap: wrap;
}
.dh-mode-label { font-size: 12px; color: var(--font-secondary); }
.dh-mode :deep(.el-radio-button__inner) { padding: 5px 8px; font-size: 12px; }

/* ---------------- 中间对话主区 ---------------- */
.board {
  flex: 1;
  min-width: 0;
  background: var(--bg-card);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-1);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.msgs { flex: 1; overflow: auto; padding: 20px; }

/* 欢迎引导区 */
.welcome {
  max-width: 620px;
  margin: 34px auto 0;
  text-align: center;
  padding: 0 16px 24px;
}
.welcome-ip {
  position: relative;
  width: 150px;
  margin: 0 auto 10px;
}
/* 欢迎区 Logo（郑小财吉祥物，透明底 PNG） */
.welcome-logo {
  display: block;
  width: 100%;
  height: auto;
  object-fit: contain;
}
.welcome-title {
  margin: 0 0 8px;
  font-size: 22px;
  font-weight: 700;
  color: var(--font-title);
}
.welcome-desc {
  margin: 0 auto 22px;
  max-width: 440px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--font-secondary);
}
.welcome-groups {
  display: flex;
  flex-direction: column;
  gap: 14px;
  text-align: left;
}
.wgroup-label {
  font-size: 12px;
  color: var(--font-placeholder);
  margin-bottom: 7px;
  letter-spacing: .5px;
}
.wgroup-chips { display: flex; flex-wrap: wrap; gap: 8px; }
.tip-chip {
  padding: 7px 14px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-pill);
  background: var(--bg-muted);
  color: var(--font-body);
  font-size: 13px;
  cursor: pointer;
  transition: all .18s ease;
}
.tip-chip:hover {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  transform: translateY(-1px);
}

/* 消息行：头像 + 气泡 */
.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 18px;
}
.msg-row.user { justify-content: flex-end; }
.msg-row.assistant { justify-content: flex-start; }

.avatar {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  overflow: hidden;
}
.ai-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-primary-soft);
  border: 1px solid var(--border-color);
  padding: 2px;
}
.ai-avatar img { width: 100%; height: 100%; object-fit: contain; }
.user-avatar :deep(.el-avatar) { border: 2px solid var(--border-color); }

.bubble { max-width: 74%; min-width: 0; }
.bubble .content {
  padding: 12px 14px;
  border-radius: var(--radius-lg);
  white-space: normal;
  line-height: 1.65;
  word-break: break-word;
  font-size: 14.5px;
}
.md-body :deep(p:last-child) { margin-bottom: 0; }
.md-body :deep(ul), .md-body :deep(ol) { padding-left: 1.4em; margin: .4em 0; }
.md-body :deep(li) { margin: .15em 0; }
.md-body :deep(code) { background: rgba(0,0,0,.06); padding: 1px 4px; border-radius: 3px; font-size: .92em; }
.md-body :deep(pre) { background: rgba(0,0,0,.06); padding: 8px 10px; border-radius: 6px; overflow: auto; }
.md-body :deep(pre code) { background: none; padding: 0; }
.md-body :deep(h1), .md-body :deep(h2), .md-body :deep(h3) { font-size: 1em; margin: .5em 0 .3em; }
.md-body :deep(a) { color: var(--color-primary); }
.md-body :deep(blockquote) { margin: .4em 0; padding-left: .8em; border-left: 3px solid var(--border-color); color: var(--font-sub); }
.md-body :deep(table) { border-collapse: collapse; }
.md-body :deep(th), .md-body :deep(td) { border: 1px solid var(--border-color); padding: 4px 8px; }
.msg-row.user .content {
  background: var(--color-primary);
  color: var(--font-on-primary);
  border-top-right-radius: var(--radius-sm);
}
.msg-row.assistant .content {
  background: var(--bg-card);
  color: var(--font-body);
  border: 1px solid var(--border-color);
  border-left: 3px solid var(--color-primary);
  border-top-left-radius: var(--radius-sm);
}

/* AI 等待：骨架 + 思考点 */
.loading-content {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 190px;
}
.skel-line {
  height: 11px;
  border-radius: var(--radius-sm);
  background: linear-gradient(90deg, var(--bg-muted) 25%, var(--bg-hover) 37%, var(--bg-muted) 63%);
  background-size: 400% 100%;
  animation: skel 1.4s ease infinite;
}
.skel-line.w80 { width: 82%; }
.skel-line.w60 { width: 58%; }
@keyframes skel {
  0% { background-position: 100% 50%; }
  100% { background-position: 0 50%; }
}
.loading-tip { display: inline-flex; align-items: center; gap: 8px; color: var(--font-secondary); }
.loading-text { font-size: 13px; }
.dot-pulse { display: inline-flex; align-items: center; gap: 4px; }
.dot-pulse i {
  width: 6px; height: 6px;
  border-radius: 50%;
  background: var(--color-primary);
  opacity: .35;
  animation: pulse-dot 1.2s ease-in-out infinite;
}
.dot-pulse i:nth-child(2) { animation-delay: .2s; }
.dot-pulse i:nth-child(3) { animation-delay: .4s; }
@keyframes pulse-dot {
  0%, 80%, 100% { opacity: .3; transform: translateY(0); }
  40% { opacity: 1; transform: translateY(-3px); }
}

/* 来源卡片 */
.sources { margin-top: 8px; }
.sources-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--font-secondary);
  margin-bottom: 6px;
}
.sources-count {
  padding: 0 6px;
  border-radius: var(--radius-pill);
  background: var(--bg-muted);
  color: var(--font-secondary);
  font-size: 11px;
  line-height: 16px;
}
.source-card {
  display: flex;
  gap: 8px;
  padding: 8px 10px;
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
  background: var(--bg-muted);
  margin-bottom: 6px;
}
.src-dot {
  width: 6px; height: 6px;
  margin-top: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: var(--color-primary);
}
.source-card.web .src-dot { background: var(--color-success); }
.src-main { min-width: 0; flex: 1; }
.src-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--font-title);
}
.src-name a { color: var(--color-primary); }
.src-name a:hover { text-decoration: underline; }
.src-tag {
  padding: 0 5px;
  border-radius: var(--radius-sm);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 10.5px;
  font-weight: 500;
  line-height: 16px;
}
.source-card.web .src-tag { background: var(--color-success-soft); color: #4E7A1E; }
.src-bar {
  height: 3px;
  border-radius: var(--radius-pill);
  background: var(--border-color);
  margin: 6px 0 5px;
  overflow: hidden;
}
.src-bar i { display: block; height: 100%; background: var(--color-primary); border-radius: var(--radius-pill); }
.src-snippet {
  font-size: 12px;
  line-height: 1.55;
  color: var(--font-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 点赞 / 点踩 / 复制 */
.fb { display: flex; align-items: center; gap: 8px; margin-top: 10px; }
.fb-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  height: 28px;
  padding: 0 11px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-pill);
  background: var(--bg-card);
  color: var(--font-secondary);
  font-size: 12.5px;
  cursor: pointer;
  transition: all .18s ease;
}
.fb-btn:hover { transform: translateY(-1px); box-shadow: var(--shadow-1); }
.fb-btn.like:hover { color: var(--color-primary); border-color: var(--color-primary); background: var(--color-primary-soft); }
.fb-btn.dislike:hover { color: var(--color-danger); border-color: var(--color-danger); background: var(--color-danger-soft); }
.fb-btn svg { display: block; flex-shrink: 0; }

/* 输入区 */
.input {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  padding: 12px;
  border-top: 1px solid var(--border-color-light);
}
/* 悬浮模式：输入区让出右下角悬浮球的区域，避免遮挡语音输入/发送按钮 */
.input.orb-gap { padding-right: 166px; }
.mic-btn { flex-shrink: 0; }
.mic-btn.listening { animation: mic-pulse 1.2s ease-in-out infinite; }
@keyframes mic-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(217, 83, 79, .45); }
  50% { box-shadow: 0 0 0 8px rgba(217, 83, 79, 0); }
}
.search-notice { font-size: 12px; color: var(--font-secondary); margin-bottom: 6px; }
.tag-web {
  display: inline-block;
  margin-right: 6px;
  padding: 0 6px;
  border-radius: var(--radius-sm);
  background: var(--color-success-soft);
  color: #4E7A1E;
  font-size: 11.5px;
  line-height: 18px;
}

/* ---------------- 数字人：侧栏 / 悬浮 ---------------- */
.dh-col { width: 340px; flex-shrink: 0; min-height: 0; }

.dh-float-panel {
  position: fixed;
  right: 24px;
  bottom: 24px;
  width: 286px;
  max-height: 70vh;
  z-index: 2100;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-3);
  overflow: hidden;
}
.float-close {
  position: absolute;
  top: 8px; right: 10px;
  z-index: 2;
  width: 24px; height: 24px;
  border: none;
  border-radius: 50%;
  background: rgba(27, 58, 99, .08);
  color: var(--font-secondary);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
}
.float-close:hover { background: rgba(27, 58, 99, .16); }

.dh-orb {
  position: fixed;
  right: 26px;
  bottom: 26px;
  width: 132px;
  height: 168px;
  z-index: 2090;
  border: 1px solid var(--border-color);
  border-radius: 66px 66px 22px 22px;
  background: var(--bg-card);
  box-shadow: var(--shadow-2);
  cursor: pointer;
  padding: 0;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  touch-action: none; /* 允许指针拖动，不触发触摸滚动 */
}
.dh-orb:hover { box-shadow: var(--shadow-3); }
/* 悬浮球内的 3D 人物铺满圆形窗口 */
.dh-orb :deep(.dh-card) { height: 100%; width: 100%; }
.pop-enter-active, .pop-leave-active { transition: all .2s ease; }
.pop-enter-from, .pop-leave-to { opacity: 0; transform: translateY(10px) scale(.96); }

/* ---------------- 响应式断点 ---------------- */
@media (max-width: 1280px) {
  .bubble { max-width: 82%; }
}
@media (max-width: 900px) {
  .dh-col { display: none; }
  .msgs { padding: 14px; }
  .bubble { max-width: 90%; }
}
</style>
