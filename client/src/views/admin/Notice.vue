<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="标题" style="width: 220px" clearable />
      <el-button type="primary" @click="load">查询</el-button>
      <el-button @click="open()">发布公告</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="title" label="标题" />
      <el-table-column prop="adminName" label="发布人" width="120" />
      <el-table-column label="置顶" width="80"><template #default="{ row }">{{ row.isTop ? '是' : '否' }}</template></el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="90" />
      <el-table-column prop="createTime" label="时间" width="170" />
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button text type="primary" @click="open(row)">编辑</el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
    <el-dialog v-model="visible" :title="form.id ? '编辑公告' : '发布公告'" width="680px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="6" /></el-form-item>
        <el-form-item label="置顶">
          <el-switch v-model="form.is_top" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%"><el-option :value="1" label="发布" /><el-option :value="0" label="草稿" /></el-select>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchNotices, createNotice, updateNotice, deleteNotice } from '../../api'
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const visible = ref(false)
const form = ref({})
const load = async () => {
  const res = await fetchNotices({ page: page.value, size, keyword: keyword.value })
  list.value = res.data.records
  total.value = res.data.total
}
const open = (row) => {
  form.value = row ? { id: row.id, title: row.title, content: row.content, is_top: row.isTop, status: row.status } : { title: '', content: '', is_top: 0, status: 1 }
  visible.value = true
}
const save = async () => {
  if (form.value.id) await updateNotice(form.value.id, form.value)
  else await createNotice(form.value)
  visible.value = false
  load()
}
const remove = async (row) => {
  await ElMessageBox.confirm('确认删除？')
  await deleteNotice(row.id)
  ElMessage.success('已删除')
  load()
}
load()
</script>
