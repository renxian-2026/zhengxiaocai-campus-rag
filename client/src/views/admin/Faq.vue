<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="问题" style="width: 220px" clearable />
      <el-button type="primary" @click="load">查询</el-button>
      <el-button @click="open()">新增问题</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="question" label="问题" />
      <el-table-column prop="categoryName" label="分类" width="120" />
      <el-table-column prop="viewCount" label="浏览" width="90" />
      <el-table-column prop="status" label="状态" width="90">
        <template #default="{ row }">{{ row.status === 1 ? '显示' : '隐藏' }}</template>
      </el-table-column>
      <el-table-column prop="createTime" label="时间" width="170" />
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button text type="primary" @click="open(row)">编辑</el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
    <el-dialog v-model="visible" :title="form.id ? '编辑问题' : '新增问题'" width="640px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="问题"><el-input v-model="form.question" /></el-form-item>
        <el-form-item label="答案"><el-input v-model="form.answer" type="textarea" :rows="5" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category_id" style="width: 100%"><el-option v-for="c in cats" :key="c.id" :label="c.name" :value="c.id" /></el-select>
        </el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort_num" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%"><el-option :value="1" label="显示" /><el-option :value="0" label="隐藏" /></el-select>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchFaq, createFaq, updateFaq, deleteFaq, fetchCategories } from '../../api'
const keyword = ref('')
const list = ref([])
const cats = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const visible = ref(false)
const form = ref({})
const load = async () => {
  const res = await fetchFaq({ page: page.value, size, keyword: keyword.value })
  list.value = res.data.records
  total.value = res.data.total
}
const open = (row) => {
  form.value = row ? { id: row.id, question: row.question, answer: row.answer, category_id: row.categoryId, sort_num: row.sortNum, status: row.status } : { question: '', answer: '', category_id: 1, sort_num: 0, status: 1 }
  visible.value = true
}
const save = async () => {
  if (form.value.id) await updateFaq(form.value.id, form.value)
  else await createFaq(form.value)
  visible.value = false
  load()
}
const remove = async (row) => {
  await ElMessageBox.confirm('确认删除？')
  await deleteFaq(row.id)
  ElMessage.success('已删除')
  load()
}
fetchCategories().then((r) => { cats.value = r.data })
load()
</script>
