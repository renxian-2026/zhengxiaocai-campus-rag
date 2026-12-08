<template>
  <div class="dash">
    <!-- ============ 指标卡：白底 + 左侧色条（去掉彩色渐变） ============ -->
    <el-row :gutter="16">
      <el-col :xs="24" :sm="12" :lg="6" v-for="item in cards" :key="item.label">
        <div class="stat-card" :class="`c-${item.tone}`">
          <div class="stat-top">
            <span class="stat-label">{{ item.label }}</span>
            <el-icon class="stat-icon"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-num">{{ item.value }}</div>
          <div class="stat-sub">{{ item.sub }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt">
      <el-col :xs="24" :lg="14">
        <div class="page-card chart-card">
          <div class="card-head">
            <span class="card-title">近 7 日提问量</span>
            <span class="card-sub">反映知识服务的实际使用强度</span>
          </div>
          <div v-if="loading" class="chart-skeleton"><div class="skeleton-line w90"></div><div class="skeleton-line w70"></div><div class="skeleton-line w80"></div><div class="skeleton-line w60"></div></div>
          <div v-show="!loading" ref="lineRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="10">
        <div class="page-card chart-card">
          <div class="card-head">
            <span class="card-title">知识库分类占比</span>
            <span class="card-sub">共 {{ totalDocs }} 份文档</span>
          </div>
          <div v-if="loading" class="chart-skeleton"><div class="skeleton-line w80"></div><div class="skeleton-line w60"></div><div class="skeleton-line w90"></div><div class="skeleton-line w50"></div></div>
          <div v-show="!loading" ref="pieRef" class="chart"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt">
      <el-col :xs="24" :lg="14">
        <div class="page-card chart-card">
          <div class="card-head">
            <span class="card-title">各分类问答热度</span>
            <span class="card-sub">哪些主题最常被问到</span>
          </div>
          <div v-if="loading" class="chart-skeleton"><div class="skeleton-line w70"></div><div class="skeleton-line w90"></div><div class="skeleton-line w60"></div><div class="skeleton-line w80"></div></div>
          <div v-show="!loading" ref="barRef" class="chart"></div>
        </div>
      </el-col>

      <el-col :xs="24" :lg="10">
        <div class="page-card todo-card">
          <div class="card-head">
            <span class="card-title">需要关注</span>
            <span class="card-sub">点击可跳转到对应页面</span>
          </div>
          <div class="todo-list">
            <div class="todo-item" @click="go('/admin/users')">
              <span class="todo-dot warn"></span>
              <div class="todo-main">
                <div class="todo-name">已禁用的学生账号</div>
                <div class="todo-desc">如需恢复请到学生管理编辑状态</div>
              </div>
              <span class="todo-num">{{ disabledUsers }}</span>
            </div>
            <div class="todo-item" @click="go('/admin/feedback')">
              <span class="todo-dot danger"></span>
              <div class="todo-main">
                <div class="todo-name">累计问答反馈</div>
                <div class="todo-desc">点踩记录值得优先复核</div>
              </div>
              <span class="todo-num">{{ feedbackTotal }}</span>
            </div>
            <div class="todo-item" @click="go('/admin/kb/document')">
              <span class="todo-dot ok"></span>
              <div class="todo-main">
                <div class="todo-name">知识库文件</div>
                <div class="todo-desc">文档越多，答案覆盖越完整</div>
              </div>
              <span class="todo-num">{{ totalDocs }}</span>
            </div>
          </div>

          <div class="card-head mt-sm">
            <span class="card-title">最新问答反馈</span>
          </div>
          <el-table :data="feedbacks" size="small" style="width: 100%" :empty-text="loading ? '加载中…' : '暂无反馈'">
            <el-table-column prop="realName" label="学生" width="90" />
            <el-table-column prop="feedbackType" label="类型" width="72">
              <template #default="{ row }">
                <span class="fb-tag" :class="row.feedbackType === 'like' ? 'like' : 'dislike'">
                  {{ row.feedbackType === 'like' ? '点赞' : '点踩' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="content" label="说明" show-overflow-tooltip />
            <el-table-column prop="createTime" label="时间" width="150" />
          </el-table>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { fetchOverview, fetchCharts, fetchUsers, fetchFeedback } from '../../api'
import { useTheme } from '../../composables/useTheme'

const router = useRouter()
const { isDark } = useTheme()
const go = (path) => router.push(path)

const loading = ref(true)
const totalDocs = ref(0)
const disabledUsers = ref(0)
const feedbackTotal = ref(0)
const feedbacks = ref([])

const cards = reactive([
  { label: '学生人数', value: 0, sub: '累计注册账号', tone: 'blue', icon: 'User' },
  { label: '知识库文件', value: 0, sub: '已入库文档', tone: 'green', icon: 'Document' },
  { label: '问答会话', value: 0, sub: '累计会话数', tone: 'gold', icon: 'ChatDotRound' },
  { label: '学生提问数', value: 0, sub: '累计提问条数', tone: 'indigo', icon: 'Comment' }
])

const lineRef = ref()
const pieRef = ref()
const barRef = ref()
/** 已创建的图表实例，卸载时统一销毁（同时修掉原实现的内存泄漏） */
let charts = []
let chartData = null

/** 读取当前主题下的设计令牌色值（暗色主题自动跟随） */
const cssVar = (name, fallback) => {
  const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return v || fallback
}

const renderCharts = () => {
  if (!chartData) return
  destroyCharts()

  const primary = cssVar('--color-primary', '#2B5EA7')
  const axisColor = cssVar('--font-secondary', '#6B7C99')
  const splitColor = cssVar('--border-color-light', '#EEF2F7')
  const textColor = cssVar('--font-title', '#1B3A63')
  const palette = [
    cssVar('--color-primary', '#2B5EA7'),
    cssVar('--brand-green', '#7CB342'),
    cssVar('--brand-gold', '#F2C94C'),
    cssVar('--brand-ink', '#1B3A63'),
    '#5B7FA6',
    '#95AFD3'
  ]

  const axis = {
    axisLine: { lineStyle: { color: splitColor } },
    axisLabel: { color: axisColor, fontSize: 11 },
    splitLine: { lineStyle: { color: splitColor } }
  }

  // 折线：提问趋势
  const line = echarts.init(lineRef.value)
  line.setOption({
    grid: { left: 44, right: 18, top: 22, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', boundaryGap: false, data: chartData.questionTrend.dates, ...axis },
    yAxis: { type: 'value', ...axis },
    series: [{
      type: 'line',
      smooth: true,
      symbolSize: 6,
      data: chartData.questionTrend.values,
      lineStyle: { width: 2.5, color: primary },
      itemStyle: { color: primary },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: hexToRgba(primary, 0.26) },
          { offset: 1, color: hexToRgba(primary, 0.02) }
        ])
      }
    }]
  })

  // 环形：分类占比，中心显示总文档数
  const pie = echarts.init(pieRef.value)
  pie.setOption({
    color: palette,
    tooltip: { trigger: 'item', formatter: '{b}：{c} 份（{d}%）' },
    legend: { bottom: 0, textStyle: { color: axisColor, fontSize: 11 }, icon: 'circle' },
    series: [{
      type: 'pie',
      radius: ['48%', '68%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      label: { show: false },
      data: chartData.categoryPie,
      itemStyle: { borderColor: cssVar('--bg-card', '#fff'), borderWidth: 2 }
    }],
    graphic: [{
      type: 'text',
      left: 'center',
      top: '38%',
      style: { text: String(totalDocs.value), fill: textColor, fontSize: 26, fontWeight: 700, textAlign: 'center' }
    }, {
      type: 'text',
      left: 'center',
      top: '47%',
      style: { text: '份文档', fill: axisColor, fontSize: 12, textAlign: 'center' }
    }]
  })

  // 柱：分类热度
  const bar = echarts.init(barRef.value)
  bar.setOption({
    grid: { left: 44, right: 18, top: 22, bottom: 46 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: chartData.categoryBar.map((i) => i.name),
      ...axis,
      axisLabel: { color: axisColor, fontSize: 11, interval: 0, rotate: chartData.categoryBar.length > 5 ? 26 : 0 }
    },
    yAxis: { type: 'value', ...axis },
    series: [{
      type: 'bar',
      barMaxWidth: 34,
      data: chartData.categoryBar.map((i) => i.value),
      itemStyle: { color: primary, borderRadius: [6, 6, 0, 0] }
    }]
  })

  charts = [line, pie, bar]
}

const destroyCharts = () => {
  charts.forEach((c) => { try { c.dispose() } catch (e) { /* 忽略 */ } })
  charts = []
}

const resizeCharts = () => charts.forEach((c) => { try { c.resize() } catch (e) { /* 忽略 */ } })

/** #RRGGBB → rgba()，用于图表渐变 */
const hexToRgba = (hex, alpha) => {
  const h = String(hex).replace('#', '')
  if (h.length !== 6) return hex
  const r = parseInt(h.slice(0, 2), 16)
  const g = parseInt(h.slice(2, 4), 16)
  const b = parseInt(h.slice(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

const loadData = async () => {
  loading.value = true
  try {
    const ov = await fetchOverview()
    cards[0].value = ov.data.userCount ?? 0
    cards[1].value = ov.data.documentCount ?? 0
    cards[2].value = ov.data.sessionCount ?? 0
    cards[3].value = ov.data.messageCount ?? 0
    totalDocs.value = ov.data.documentCount ?? 0

    const ch = await fetchCharts()
    chartData = ch.data
    feedbacks.value = ch.data.latestFeedback || []
  } catch (e) {
    // 数据加载失败不阻塞页面，图表保持空态
  } finally {
    loading.value = false
  }

  // 待办数据：已禁用学生 / 反馈总数（失败则保留 0）
  try {
    const du = await fetchUsers({ page: 1, size: 1, status: 0, keyword: '' })
    disabledUsers.value = du.data.total ?? 0
  } catch (e) { /* 忽略 */ }
  try {
    const fb = await fetchFeedback({ page: 1, size: 1 })
    feedbackTotal.value = fb.data.total ?? 0
  } catch (e) { /* 忽略 */ }
}

onMounted(async () => {
  await loadData()
  renderCharts()
  window.addEventListener('resize', resizeCharts)
})

// 明暗主题切换时按新令牌重建图表配色
watch(isDark, () => {
  if (chartData) renderCharts()
})

onUnmounted(() => {
  window.removeEventListener('resize', resizeCharts)
  destroyCharts()
})
</script>

<style scoped>
.dash { max-width: 1600px; }
.mt { margin-top: 16px; }
.mt-sm { margin-top: 20px; }

/* ---------------- 指标卡 ---------------- */
.stat-card {
  position: relative;
  background: var(--bg-card);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-1);
  padding: 16px 18px 16px 22px;
  overflow: hidden;
  transition: box-shadow .18s ease, transform .18s ease;
}
.stat-card:hover { box-shadow: var(--shadow-2); transform: translateY(-1px); }
/* 左侧 4px 色条取代彩色渐变底 */
.stat-card::before {
  content: '';
  position: absolute;
  left: 0; top: 0; bottom: 0;
  width: 4px;
  background: var(--color-primary);
}
.stat-card.c-green::before { background: var(--brand-green); }
.stat-card.c-gold::before { background: var(--brand-gold); }
.stat-card.c-indigo::before { background: var(--brand-ink); }

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.stat-label { font-size: 13px; color: var(--font-secondary); }
.stat-icon { color: var(--font-placeholder); font-size: 16px; }
.stat-num {
  font-size: 30px;
  font-weight: 800;
  line-height: 1.1;
  color: var(--font-title);
  font-variant-numeric: tabular-nums;
}
.stat-sub { margin-top: 6px; font-size: 12px; color: var(--font-placeholder); }

/* ---------------- 图表卡 ---------------- */
.chart-card { padding: 16px 18px; }
.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}
.card-title { font-size: 15px; font-weight: 600; color: var(--font-title); }
.card-sub { font-size: 12px; color: var(--font-placeholder); }
.chart { height: 300px; width: 100%; }
.chart-skeleton { height: 300px; display: flex; flex-direction: column; justify-content: center; gap: 16px; padding: 0 12px; }
.skeleton-line { height: 14px; border-radius: var(--radius-sm); background: linear-gradient(90deg, var(--bg-muted) 25%, var(--bg-hover) 37%, var(--bg-muted) 63%); background-size: 400% 100%; animation: skel 1.4s ease infinite; }
.w90 { width: 90%; } .w80 { width: 80%; } .w70 { width: 70%; } .w60 { width: 60%; } .w50 { width: 50%; }
@keyframes skel { 0% { background-position: 100% 50%; } 100% { background-position: 0 50%; } }

/* ---------------- 待办卡 ---------------- */
.todo-card { padding: 16px 18px; }
.todo-list { display: flex; flex-direction: column; gap: 8px; }
.todo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
  background: var(--bg-muted);
  cursor: pointer;
  transition: all .18s ease;
}
.todo-item:hover { border-color: var(--color-primary); background: var(--color-primary-soft); }
.todo-dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
.todo-dot.warn { background: var(--color-warning); }
.todo-dot.danger { background: var(--color-danger); }
.todo-dot.ok { background: var(--brand-green); }
.todo-main { flex: 1; min-width: 0; }
.todo-name { font-size: 13.5px; color: var(--font-body); }
.todo-desc { margin-top: 2px; font-size: 11.5px; color: var(--font-placeholder); }
.todo-num { font-size: 18px; font-weight: 700; color: var(--font-title); font-variant-numeric: tabular-nums; }

.fb-tag {
  padding: 1px 7px;
  border-radius: var(--radius-sm);
  font-size: 11.5px;
}
.fb-tag.like { background: var(--color-primary-soft); color: var(--color-primary); }
.fb-tag.dislike { background: var(--color-danger-soft); color: var(--color-danger); }
</style>
