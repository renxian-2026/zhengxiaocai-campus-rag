<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="文件名" style="width: 200px" clearable />
      <el-select v-model="categoryId" placeholder="分类" clearable style="width: 160px">
        <el-option v-for="c in cats" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button @click="openUpload">上传文件</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="fileName" label="文件名" />
      <el-table-column prop="categoryName" label="分类" />
      <el-table-column prop="fileType" label="类型" width="90" />
      <el-table-column prop="fileSize" label="大小" width="110" />
      <el-table-column label="向量化" width="100">
        <template #default="{ row }">{{ vectorStatusText(row.vectorStatus) }}</template>
      </el-table-column>
      <el-table-column prop="chunkCount" label="分片数" width="90" />
      <el-table-column prop="createTime" label="上传时间" width="170" />
      <el-table-column label="操作" width="240">
        <template #default="{ row }">
          <el-button text type="primary" @click="doVec(row)">向量化</el-button>
          <el-button text @click="openChunks(row)">分片</el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
    <el-dialog v-model="showUpload" title="上传知识库文件" width="480px">
      <el-form label-width="90px">
        <el-form-item label="分类">
          <el-select v-model="uploadCat" placeholder="请选择分类" clearable style="width: 100%"><el-option v-for="c in cats" :key="c.id" :label="c.name" :value="c.id" /></el-select>
        </el-form-item>
        <el-form-item label="文件">
          <el-upload ref="uploadRef" :auto-upload="false" :limit="1" accept=".txt,.doc,.docx,.pdf,.md,.markdown" :on-change="onFile" :on-remove="onFileRemove">
            <el-button>选择 txt/doc/pdf/md</el-button>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="showUpload=false">取消</el-button><el-button type="primary" @click="doUpload">上传</el-button></template>
    </el-dialog>
    <el-dialog v-model="chunkVisible" title="文档分片" width="780px">
      <el-table :data="chunks" style="width: 100%">
        <el-table-column prop="chunkIndex" label="序号" width="80" />
        <el-table-column prop="charCount" label="字数" width="80" />
        <el-table-column prop="content" label="内容" show-overflow-tooltip />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchCategories, fetchDocuments, uploadDocument, vectorizeDocument, fetchChunks, deleteDocument } from '../../../api'

const keyword = ref('')
const categoryId = ref()
const cats = ref([])
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const showUpload = ref(false)
const uploadCat = ref()
const fileObj = ref()
const uploadRef = ref()
const chunkVisible = ref(false)
const chunks = ref([])

/** 向量化状态英文转中文显示 */
const vectorStatusMap = { pending: '待处理', done: '完成', fail: '失败' }
const vectorStatusText = (status) => vectorStatusMap[status] || status || '-'

/** 打开上传弹窗并清空表单 */
const openUpload = async () => {
  uploadCat.value = undefined
  fileObj.value = undefined
  showUpload.value = true
  await nextTick()
  uploadRef.value?.clearFiles()
}

const loadCats = async () => { cats.value = (await fetchCategories()).data }
const load = async () => {
  const res = await fetchDocuments({ page: page.value, size, keyword: keyword.value, category_id: categoryId.value || 0 })
  list.value = res.data.records
  total.value = res.data.total
}
const onFile = (f) => { fileObj.value = f.raw }
const onFileRemove = () => { fileObj.value = undefined }
const doUpload = async () => {
  if (!uploadCat.value || !fileObj.value) return ElMessage.warning('请选择分类和文件')
  const form = new FormData()
  form.append('category_id', uploadCat.value)
  form.append('file', fileObj.value)
  await uploadDocument(form)
  showUpload.value = false
  ElMessage.success('上传成功')
  load()
}
const doVec = async (row) => {
  await vectorizeDocument(row.id)
  ElMessage.success('向量化完成')
  load()
}
const openChunks = async (row) => {
  const res = await fetchChunks(row.id, { page: 1, size: 50 })
  chunks.value = res.data.records
  chunkVisible.value = true
}
const remove = async (row) => {
  await ElMessageBox.confirm('删除后将同时清除向量，确认继续？')
  await deleteDocument(row.id)
  load()
}
loadCats()
load()
</script>
