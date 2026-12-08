<template>
  <div class="page-card">
    <!-- ============ 筛选条 ============ -->
    <div class="toolbar">
      <el-input
        v-model="keyword"
        placeholder="学号 / 姓名 / 手机"
        style="width: 220px"
        clearable
        prefix-icon="Search"
        @keyup.enter="reload"
        @clear="reload"
      />
      <el-select v-model="status" style="width: 132px" @change="reload">
        <el-option label="全部状态" :value="-1" />
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <el-button type="primary" @click="reload">查询</el-button>
      <el-button @click="resetFilters">重置</el-button>

      <div class="spacer"></div>

      <!-- 列设置：显隐由前端维护，选择持久化 -->
      <el-popover placement="bottom-end" :width="200" trigger="click">
        <template #reference>
          <el-button><el-icon class="mr4"><Setting /></el-icon>列设置</el-button>
        </template>
        <div class="col-setting">
          <div class="col-setting-title">显示的列</div>
          <el-checkbox-group v-model="visibleCols">
            <el-checkbox v-for="c in COLUMNS" :key="c.key" :value="c.key" :disabled="c.locked">
              {{ c.label }}
            </el-checkbox>
          </el-checkbox-group>
        </div>
      </el-popover>

      <el-button type="primary" plain @click="openForm()">
        <el-icon class="mr4"><Plus /></el-icon>新增学生
      </el-button>
    </div>

    <!-- ============ 已选条件回显 ============ -->
    <div v-if="activeChips.length" class="chips">
      <span class="chips-label">已选条件</span>
      <span v-for="c in activeChips" :key="c.key" class="chip">
        {{ c.label }}
        <i role="button" :aria-label="`清除${c.label}`" @click="clearChip(c.key)">×</i>
      </span>
    </div>

    <!-- ============ 批量操作条 ============ -->
    <transition name="fade">
      <div v-if="selected.length" class="bulk-bar">
        <span class="bulk-count">已选 <b>{{ selected.length }}</b> 项</span>
        <el-button size="small" @click="bulkToggle(1)">批量启用</el-button>
        <el-button size="small" @click="bulkToggle(0)">批量禁用</el-button>
        <el-button size="small" type="danger" plain @click="bulkRemove">批量删除</el-button>
        <el-button size="small" text @click="clearSelection">取消选择</el-button>
      </div>
    </transition>

    <!-- ============ 表格：加载 / 失败 / 空 / 数据 四态 ============ -->
    <div v-if="loading" class="skeleton-wrap">
      <div v-for="n in 6" :key="n" class="skeleton-row">
        <div class="skeleton-line" :style="{ width: `${34 + (n % 4) * 14}%` }"></div>
      </div>
    </div>

    <div v-else-if="loadError" class="state-empty">
      <div class="icon"><el-icon><WarningFilled /></el-icon></div>
      <div class="title">数据加载失败</div>
      <div class="desc">{{ loadError }}</div>
      <el-button type="primary" @click="reload">重新加载</el-button>
    </div>

    <el-table
      v-else
      :data="list"
      row-key="id"
      class="wb-table"
      @selection-change="onSelect"
      @row-dblclick="openDetail"
    >
      <el-table-column type="selection" width="46" fixed="left" />
      <el-table-column v-if="show('username')" prop="username" label="学号" width="122" fixed="left" />
      <el-table-column v-if="show('realName')" prop="realName" label="姓名" width="100" />
      <el-table-column v-if="show('gender')" prop="gender" label="性别" width="76" />
      <el-table-column v-if="show('college')" prop="college" label="学院" min-width="140" show-overflow-tooltip />
      <el-table-column v-if="show('major')" prop="major" label="专业" min-width="140" show-overflow-tooltip />
      <el-table-column v-if="show('className')" prop="className" label="班级" min-width="110" show-overflow-tooltip />
      <el-table-column v-if="show('phone')" prop="phone" label="手机号" width="130" />
      <el-table-column v-if="show('status')" label="状态" width="90">
        <template #default="{ row }">
          <span class="status-tag" :class="row.status === 1 ? 'on' : 'off'">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column v-if="show('createTime')" prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" @click="openDetail(row)">详情</el-button>
          <el-dropdown @command="(c) => rowCmd(c, row)">
            <el-button text class="more-btn">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="edit">编辑资料</el-dropdown-item>
                <el-dropdown-item command="toggle">{{ row.status === 1 ? '禁用账号' : '启用账号' }}</el-dropdown-item>
                <el-dropdown-item command="delete" divided>删除</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>

      <template #empty>
        <div class="state-empty">
          <div class="icon"><el-icon><User /></el-icon></div>
          <div class="title">{{ hasFilter ? '没有符合条件的学生' : '还没有学生数据' }}</div>
          <div class="desc">{{ hasFilter ? '试试放宽筛选条件' : '点击右上角「新增学生」开始录入' }}</div>
          <el-button v-if="hasFilter" @click="resetFilters">清空筛选</el-button>
          <el-button v-else type="primary" @click="openForm()">新增学生</el-button>
        </div>
      </template>
    </el-table>

    <!-- ============ 分页 ============ -->
    <div v-if="!loading && !loadError" class="pager">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        v-model:current-page="page"
        v-model:page-size="size"
        :page-sizes="[10, 20, 50]"
        @current-change="load"
        @size-change="reload"
      />
    </div>

    <!-- ============ 详情抽屉（列表上下文不丢） ============ -->
    <el-drawer v-model="detailVisible" title="学生详情" size="400px">
      <template v-if="current">
        <div class="detail-head">
          <el-avatar :size="54" :src="current.avatar || '/uploads/avatar/user1.png'" />
          <div>
            <div class="detail-name">{{ current.realName || '—' }}</div>
            <div class="detail-sub">{{ current.username }}</div>
          </div>
          <span class="status-tag" :class="current.status === 1 ? 'on' : 'off'">
            {{ current.status === 1 ? '启用' : '禁用' }}
          </span>
        </div>
        <el-descriptions :column="1" border class="detail-desc">
          <el-descriptions-item label="性别">{{ current.gender || '—' }}</el-descriptions-item>
          <el-descriptions-item label="学院">{{ current.college || '—' }}</el-descriptions-item>
          <el-descriptions-item label="专业">{{ current.major || '—' }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ current.className || '—' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ current.phone || '—' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ current.createTime || '—' }}</el-descriptions-item>
        </el-descriptions>
        <div class="detail-actions">
          <el-button type="primary" @click="openForm(current)">编辑资料</el-button>
          <el-button @click="toggleStatus(current)">
            {{ current.status === 1 ? '禁用账号' : '启用账号' }}
          </el-button>
        </div>
      </template>
    </el-drawer>

    <!-- ============ 新增 / 编辑弹窗 ============ -->
    <el-dialog v-model="visible" :title="form.id ? '编辑学生' : '新增学生'" width="520px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="学号"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" placeholder="默认 123456" />
        </el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.real_name" /></el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio value="男">男</el-radio>
            <el-radio value="女">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="学院"><el-input v-model="form.college" /></el-form-item>
        <el-form-item label="专业"><el-input v-model="form.major" /></el-form-item>
        <el-form-item label="班级"><el-input v-model="form.class_name" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option :value="1" label="启用" />
            <el-option :value="0" label="禁用" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchUsers, createUser, updateUser, deleteUser } from '../../api'

/* ---------------- 列设置 ---------------- */
const COLUMNS = [
  { key: 'username', label: '学号', locked: true },
  { key: 'realName', label: '姓名', locked: true },
  { key: 'gender', label: '性别' },
  { key: 'college', label: '学院' },
  { key: 'major', label: '专业' },
  { key: 'className', label: '班级' },
  { key: 'phone', label: '手机号' },
  { key: 'status', label: '状态' },
  { key: 'createTime', label: '创建时间' }
]
const COL_KEY = 'adminUsersCols'
const DEFAULT_COLS = COLUMNS.map((c) => c.key)
const visibleCols = ref([...DEFAULT_COLS])
const show = (key) => visibleCols.value.includes(key)
// 列设置持久化
watch(visibleCols, (v) => {
  try { localStorage.setItem(COL_KEY, JSON.stringify(v)) } catch (e) { /* 忽略 */ }
}, { deep: true })

/* ---------------- 列表状态 ---------------- */
const keyword = ref('')
const status = ref(-1)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const loadError = ref('')
const selected = ref([])

const hasFilter = computed(() => !!keyword.value.trim() || status.value !== -1)

/** 已选筛选条件（chip 回显） */
const activeChips = computed(() => {
  const chips = []
  if (keyword.value.trim()) chips.push({ key: 'keyword', label: `关键词：${keyword.value.trim()}` })
  if (status.value === 1) chips.push({ key: 'status', label: '状态：启用' })
  if (status.value === 0) chips.push({ key: 'status', label: '状态：禁用' })
  return chips
})

const clearChip = (key) => {
  if (key === 'keyword') keyword.value = ''
  if (key === 'status') status.value = -1
  reload()
}
const resetFilters = () => {
  keyword.value = ''
  status.value = -1
  page.value = 1
  load()
}

/* ---------------- 数据加载 ---------------- */
const load = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const res = await fetchUsers({ page: page.value, size: size.value, keyword: keyword.value, status: status.value })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    loadError.value = e?.message || '请检查网络或后端服务'
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }

/* ---------------- 选择 / 批量 ---------------- */
const onSelect = (rows) => { selected.value = rows }
const clearSelection = () => { selected.value = [] }

/** 把列表行转换为后端期望的下划线字段（后端为全量更新） */
const toPayload = (row, patch = {}) => ({
  username: row.username,
  password: '123456',
  real_name: row.realName,
  gender: row.gender,
  college: row.college,
  major: row.major,
  class_name: row.className,
  phone: row.phone,
  status: row.status,
  ...patch
})

const bulkToggle = async (target) => {
  const rows = selected.value.filter((r) => r.status !== target)
  if (!rows.length) { ElMessage.info('所选账号已是目标状态'); return }
  await ElMessageBox.confirm(
    `确认将 ${rows.length} 个账号${target === 1 ? '启用' : '禁用'}？`,
    '批量操作',
    { type: 'warning' }
  )
  try {
    await Promise.all(rows.map((r) => updateUser(r.id, toPayload(r, { status: target }))))
    ElMessage.success(`已${target === 1 ? '启用' : '禁用'} ${rows.length} 个账号`)
    clearSelection()
    load()
  } catch (e) {
    ElMessage.error('批量操作失败，请重试')
  }
}

const bulkRemove = async () => {
  const n = selected.value.length
  await ElMessageBox.confirm(`确认删除选中的 ${n} 个学生账号？该操作不可撤销。`, '批量删除', {
    type: 'warning',
    confirmButtonText: '确认删除',
    confirmButtonClass: 'el-button--danger'
  })
  try {
    await Promise.all(selected.value.map((r) => deleteUser(r.id)))
    ElMessage.success(`已删除 ${n} 个账号`)
    clearSelection()
    load()
  } catch (e) {
    ElMessage.error('批量删除失败，请重试')
  }
}

/* ---------------- 单行操作 ---------------- */
const rowCmd = async (cmd, row) => {
  if (cmd === 'edit') openForm(row)
  else if (cmd === 'toggle') await toggleStatus(row)
  else if (cmd === 'delete') await remove(row)
}

const toggleStatus = async (row) => {
  const target = row.status === 1 ? 0 : 1
  await ElMessageBox.confirm(`确认${target === 1 ? '启用' : '禁用'}「${row.realName || row.username}」？`, '状态变更', { type: 'warning' })
  try {
    await updateUser(row.id, toPayload(row, { status: target }))
    ElMessage.success(target === 1 ? '已启用' : '已禁用')
    load()
  } catch (e) {
    ElMessage.error('操作失败，请重试')
  }
}

/* ---------------- 详情抽屉 ---------------- */
const detailVisible = ref(false)
const current = ref(null)
const openDetail = (row) => {
  current.value = row
  detailVisible.value = true
}

/* ---------------- 新增 / 编辑 ---------------- */
const visible = ref(false)
const saving = ref(false)
const form = ref({})

const openForm = (row) => {
  form.value = row
    ? {
        id: row.id,
        username: row.username,
        password: '123456',
        real_name: row.realName,
        gender: row.gender,
        college: row.college,
        major: row.major,
        class_name: row.className,
        phone: row.phone,
        status: row.status
      }
    : { username: '', password: '123456', real_name: '', gender: '男', college: '', major: '', class_name: '', phone: '', status: 1 }
  visible.value = true
}

const save = async () => {
  if (!form.value.username || !form.value.real_name) {
    ElMessage.warning('学号与姓名为必填项')
    return
  }
  saving.value = true
  try {
    if (form.value.id) await updateUser(form.value.id, form.value)
    else await createUser(form.value)
    ElMessage.success('保存成功')
    visible.value = false
    load()
  } catch (e) {
    ElMessage.error('保存失败，请重试')
  } finally {
    saving.value = false
  }
}

const remove = async (row) => {
  await ElMessageBox.confirm(`确认删除学生「${row.realName || row.username}」？`, '删除确认', {
    type: 'warning',
    confirmButtonText: '确认删除',
    confirmButtonClass: 'el-button--danger'
  })
  try {
    await deleteUser(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    ElMessage.error('删除失败，请重试')
  }
}

onMounted(() => {
  try {
    const saved = localStorage.getItem(COL_KEY)
    if (saved) {
      const arr = JSON.parse(saved)
      if (Array.isArray(arr) && arr.length) visibleCols.value = arr
    }
  } catch (e) { /* 忽略损坏的本地配置 */ }
  load()
})
</script>

<style scoped>
.mr4 { margin-right: 4px; }
.spacer { flex: 1; }

/* 列设置面板 */
.col-setting-title { font-size: 13px; color: var(--font-secondary); margin-bottom: 8px; }
.col-setting :deep(.el-checkbox) { display: flex; margin-bottom: 4px; }

/* 已选条件 chip */
.chips {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.chips-label { font-size: 12px; color: var(--font-placeholder); }
.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 6px 3px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12.5px;
}
.chip i {
  cursor: pointer;
  font-style: normal;
  width: 16px; height: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: rgba(43, 94, 167, .14);
  line-height: 1;
}
.chip i:hover { background: rgba(43, 94, 167, .26); }

/* 批量操作条 */
.bulk-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  margin-bottom: 12px;
  border-radius: var(--radius-md);
  background: var(--color-primary-soft);
  border: 1px solid var(--border-color);
}
.bulk-count { font-size: 13px; color: var(--color-primary); }
.bulk-count b { font-size: 15px; }

/* 骨架 / 三态 */
.skeleton-wrap { padding: 8px 0; }
.skeleton-row { padding: 13px 12px; border-bottom: 1px solid var(--border-color-light); }

/* 表格细节 */
.wb-table :deep(.el-table__row) { height: 52px; }
.status-tag {
  padding: 2px 9px;
  border-radius: var(--radius-pill);
  font-size: 12px;
}
.status-tag.on { background: var(--color-success-soft); color: #4E7A1E; }
.status-tag.off { background: var(--color-danger-soft); color: var(--color-danger); }
.more-btn { padding: 0 4px; }

/* 详情抽屉 */
.detail-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 16px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--border-color-light);
}
.detail-name { font-size: 17px; font-weight: 700; color: var(--font-title); }
.detail-sub { margin-top: 3px; font-size: 13px; color: var(--font-secondary); }
.detail-head .status-tag { margin-left: auto; }
.detail-desc { margin-bottom: 18px; }
.detail-actions { display: flex; gap: 10px; }

.fade-enter-active, .fade-leave-active { transition: opacity .18s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
