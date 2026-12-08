<template>
  <div class="config-page">
    <div v-if="loading" class="page-card">
      <div class="skeleton-line w40"></div>
      <div class="skeleton-line w70"></div>
      <div class="skeleton-line w55"></div>
    </div>

    <div v-else-if="loadError" class="page-card">
      <div class="state-empty">
        <div class="icon"><el-icon><WarningFilled /></el-icon></div>
        <div class="title">参数加载失败</div>
        <div class="desc">{{ loadError }}</div>
        <el-button type="primary" @click="load">重新加载</el-button>
      </div>
    </div>

    <template v-else>
      <div v-for="g in groups" :key="g.name" class="page-card group">
        <div class="group-head">
          <span class="group-title">{{ g.name }}</span>
          <span class="group-sub">{{ g.desc }}</span>
        </div>

        <div v-for="it in g.items" :key="it.configKey" class="cfg-row">
          <div class="cfg-label">
            <div class="cfg-name">{{ it.remark || it.configKey }}</div>
            <div v-if="meta(it.configKey).desc" class="cfg-desc">{{ meta(it.configKey).desc }}</div>
            <div class="cfg-tags">
              <span v-if="meta(it.configKey).range" class="cfg-range">取值 {{ meta(it.configKey).range }}</span>
              <span class="cfg-key">标识 {{ it.configKey }}</span>
            </div>
          </div>

          <div class="cfg-control">
            <!-- 开关 -->
            <el-switch
              v-if="isBool(it.configKey)"
              v-model="draft[it.configKey]"
              :active-value="1"
              :inactive-value="0"
              active-text="开启"
              inactive-text="关闭"
              inline-prompt
            />
            <!-- 数值 -->
            <el-input-number
              v-else-if="isNumber(it.configKey)"
              v-model="draft[it.configKey]"
              :min="meta(it.configKey).min"
              :max="meta(it.configKey).max"
              :step="meta(it.configKey).step || 1"
              :precision="meta(it.configKey).precision ?? 2"
              controls-position="right"
              class="num-input"
            />
            <!-- 长文本（系统提示词） -->
            <el-input
              v-else-if="isLongText(it.configKey)"
              v-model="draft[it.configKey]"
              type="textarea"
              :rows="7"
              resize="vertical"
            />
            <!-- 普通文本 -->
            <el-input v-else v-model="draft[it.configKey]" />
          </div>
        </div>
      </div>
    </template>

    <!-- 吸底保存栏 -->
    <div class="save-bar" :class="{ dirty: dirtyCount > 0 }">
      <span class="save-tip">
        <el-icon v-if="dirtyCount > 0"><InfoFilled /></el-icon>
        <el-icon v-else><CircleCheckFilled /></el-icon>
        {{ dirtyCount > 0 ? `有 ${dirtyCount} 项修改尚未保存` : '所有参数均为最新' }}
      </span>
      <div class="save-actions">
        <el-button :disabled="!dirtyCount || saving" @click="resetDraft">放弃修改</el-button>
        <el-button type="primary" :disabled="!dirtyCount || saving" :loading="saving" @click="save">保存参数</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchConfig, saveConfig } from '../../api'

/** 参数元信息：中文说明 + 合理值域，替代把 configKey 裸露成标签 */
const META = {
  temperature: { desc: '值越小回答越稳定保守，越大越发散有创意', range: '0 ~ 2', min: 0, max: 2, step: 0.1, precision: 2 },
  system_prompt: { desc: '定义「郑小财」的身份、语气与回答规范，改动立即生效', range: '建议 ≤ 1500 字' },
  rag_top_k: { desc: '每次提问从知识库取回的分片条数，越多上下文越全但更耗 token', range: '1 ~ 20', min: 1, max: 20, step: 1, precision: 0 },
  rag_score_threshold: { desc: '分片相似度低于该值时不作为上下文，用于过滤无关内容', range: '0 ~ 1', min: 0, max: 1, step: 0.05, precision: 2 },
  chunk_size: { desc: '文档切成片段的长度，过大影响检索精度，过小会割裂语义', range: '200 ~ 2000', min: 100, max: 2000, step: 50, precision: 0 },
  chunk_overlap: { desc: '相邻片段的重复长度，避免关键句被切断', range: '0 ~ 500', min: 0, max: 500, step: 10, precision: 0 },
  rag_web_search_enabled: { desc: '知识库未命中时自动联网补充资料', range: '开 / 关' },
  rag_web_search_count: { desc: '每次联网检索返回的结果条数', range: '1 ~ 10', min: 1, max: 10, step: 1, precision: 0 },
  rag_web_trigger_score: { desc: '知识库最高相似度低于该值即触发联网兜底', range: '0 ~ 1', min: 0, max: 1, step: 0.05, precision: 2 }
}
const meta = (key) => META[key] || {}

/** 分组定义（未匹配的键归入「其他参数」） */
const GROUP_DEF = [
  { name: '模型配置', desc: '对话大模型的生成行为', keys: ['temperature', 'system_prompt'] },
  { name: '检索参数（RAG）', desc: '知识库向量检索与文档切分策略', keys: ['rag_top_k', 'rag_score_threshold', 'chunk_size', 'chunk_overlap'] },
  { name: '联网搜索', desc: '知识库未命中时的兜底检索', keys: ['rag_web_search_enabled', 'rag_web_search_count', 'rag_web_trigger_score'] }
]

const BOOL_KEYS = ['rag_web_search_enabled']
const NUM_KEYS = ['temperature', 'rag_top_k', 'rag_score_threshold', 'chunk_size', 'chunk_overlap', 'rag_web_search_count', 'rag_web_trigger_score']
const LONG_KEYS = ['system_prompt']
const isBool = (k) => BOOL_KEYS.includes(k)
const isNumber = (k) => NUM_KEYS.includes(k) || isBool(k)
const isLongText = (k) => LONG_KEYS.includes(k)

const list = ref([])
const draft = ref({})
const original = ref({})
const loading = ref(true)
const saving = ref(false)
const loadError = ref('')

/** 按分组整理参数 */
const groups = computed(() => {
  const used = new Set()
  const out = GROUP_DEF.map((g) => {
    const items = g.keys.map((k) => list.value.find((i) => i.configKey === k)).filter(Boolean)
    items.forEach((i) => used.add(i.configKey))
    return { name: g.name, desc: g.desc, items }
  }).filter((g) => g.items.length)

  const rest = list.value.filter((i) => !used.has(i.configKey))
  if (rest.length) out.push({ name: '其他参数', desc: '未分类的系统参数', items: rest })
  return out
})

/** 未保存项数量 */
const dirtyCount = computed(() =>
  list.value.filter((i) => String(draft.value[i.configKey]) !== String(original.value[i.configKey])).length
)

const initDraft = () => {
  const d = {}
  for (const it of list.value) {
    d[it.configKey] = isNumber(it.configKey) ? Number(it.configValue) : it.configValue
  }
  draft.value = d
  original.value = { ...d }
}

const resetDraft = () => {
  draft.value = { ...original.value }
  ElMessage.info('已放弃未保存的修改')
}

const load = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const res = await fetchConfig()
    list.value = res.data || []
    initDraft()
  } catch (e) {
    loadError.value = e?.message || '请检查网络或后端服务'
  } finally {
    loading.value = false
  }
}

const save = async () => {
  // 保存前做值域校验，避免写入非法参数导致检索异常
  for (const it of list.value) {
    const m = meta(it.configKey)
    if (isNumber(it.configKey) && m.min != null) {
      const v = Number(draft.value[it.configKey])
      if (Number.isNaN(v) || v < m.min || v > m.max) {
        ElMessage.error(`「${it.remark || it.configKey}」应在 ${m.range} 之间`)
        return
      }
    }
  }
  saving.value = true
  try {
    await saveConfig({
      items: list.value.map((i) => ({
        config_key: i.configKey,
        config_value: String(draft.value[i.configKey])
      }))
    })
    // 用已保存值回填，保持「未保存」计数准确
    original.value = { ...draft.value }
    ElMessage.success('参数已保存并立即生效')
  } catch (e) {
    ElMessage.error('保存失败，请重试')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.config-page { max-width: 1000px; padding-bottom: 8px; }

.group { margin-bottom: 16px; padding: 18px 20px 6px; }
.group-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding-bottom: 12px;
  margin-bottom: 6px;
  border-bottom: 1px solid var(--border-color-light);
}
.group-title { font-size: 15px; font-weight: 600; color: var(--font-title); }
.group-sub { font-size: 12.5px; color: var(--font-placeholder); }

.cfg-row {
  display: flex;
  gap: 24px;
  padding: 14px 0;
  border-bottom: 1px dashed var(--border-color-light);
}
.cfg-row:last-child { border-bottom: none; }
.cfg-label { flex: 1; min-width: 0; }
.cfg-name { font-size: 14px; color: var(--font-body); font-weight: 500; }
.cfg-desc { margin-top: 5px; font-size: 12.5px; color: var(--font-secondary); line-height: 1.6; }
.cfg-tags { margin-top: 7px; display: flex; gap: 8px; flex-wrap: wrap; }
.cfg-range {
  padding: 1px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
}
.cfg-key {
  padding: 1px 8px;
  border-radius: var(--radius-pill);
  background: var(--bg-muted);
  color: var(--font-placeholder);
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
}
.cfg-control { width: 380px; flex-shrink: 0; display: flex; align-items: flex-start; }
.num-input { width: 160px; }

/* 吸底保存栏 */
.save-bar {
  position: sticky;
  bottom: 0;
  z-index: 5;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 4px;
  padding: 12px 18px;
  border-radius: var(--radius-lg);
  background: var(--bg-card);
  border: 1px solid var(--border-color-light);
  box-shadow: var(--shadow-2);
}
.save-bar.dirty { border-color: var(--color-warning); }
.save-tip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  color: var(--font-secondary);
}
.save-bar.dirty .save-tip { color: var(--color-warning); font-weight: 600; }
.save-actions { display: flex; gap: 10px; }

.skeleton-line { height: 14px; border-radius: var(--radius-sm); background: linear-gradient(90deg, var(--bg-muted) 25%, var(--bg-hover) 37%, var(--bg-muted) 63%); background-size: 400% 100%; animation: skel 1.4s ease infinite; margin-bottom: 14px; }
.w40 { width: 40%; } .w55 { width: 55%; } .w70 { width: 70%; }
@keyframes skel { 0% { background-position: 100% 50%; } 100% { background-position: 0 50%; } }

@media (max-width: 820px) {
  .cfg-row { flex-direction: column; gap: 10px; }
  .cfg-control { width: 100%; }
}
</style>
