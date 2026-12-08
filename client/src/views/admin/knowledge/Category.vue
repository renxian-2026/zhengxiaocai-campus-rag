<template>
  <div class="page-card">
    <div class="toolbar"><el-button type="primary" @click="open()">新增分类</el-button></div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="name" label="分类名称" />
      <el-table-column prop="remark" label="说明" />
      <el-table-column prop="sortNum" label="排序" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button text type="primary" @click="open(row)">编辑</el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" :title="form.id ? '编辑分类' : '新增分类'" width="460px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="form.remark" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort_num" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchCategories, createCategory, updateCategory, deleteCategory } from '../../../api'

const list = ref([])
const visible = ref(false)
const form = ref({})
const load = async () => { list.value = (await fetchCategories()).data }
const open = (row) => { form.value = row ? { id: row.id, name: row.name, remark: row.remark, sort_num: row.sortNum } : { name: '', remark: '', sort_num: 0 }; visible.value = true }
const save = async () => {
  if (form.value.id) await updateCategory(form.value.id, form.value)
  else await createCategory(form.value)
  visible.value = false
  load()
}
const remove = async (row) => {
  await ElMessageBox.confirm('确认删除该分类？')
  await deleteCategory(row.id)
  ElMessage.success('已删除')
  load()
}
load()
</script>
