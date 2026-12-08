<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="feedbackType" clearable placeholder="反馈类型" style="width: 160px">
        <el-option label="点赞" value="like" />
        <el-option label="点踩" value="dislike" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="realName" label="学生" width="120" />
      <el-table-column label="类型" width="90">
        <template #default="{ row }">{{ row.feedbackType === 'like' ? '点赞' : '点踩' }}</template>
      </el-table-column>
      <el-table-column prop="messagePreview" label="回答摘要" show-overflow-tooltip />
      <el-table-column prop="content" label="反馈说明" />
      <el-table-column prop="createTime" label="时间" width="170" />
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchFeedback } from '../../api'
const feedbackType = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const load = async () => {
  const res = await fetchFeedback({ page: page.value, size, feedback_type: feedbackType.value })
  list.value = res.data.records
  total.value = res.data.total
}
load()
</script>
