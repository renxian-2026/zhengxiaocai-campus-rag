<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="会话标题" style="width: 220px" clearable />
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="title" label="标题" />
      <el-table-column prop="realName" label="学生" />
      <el-table-column prop="messageCount" label="消息数" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column prop="updateTime" label="更新时间" width="170" />
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchAdminSessions } from '../../../api'
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const load = async () => {
  const res = await fetchAdminSessions({ page: page.value, size, keyword: keyword.value })
  list.value = res.data.records
  total.value = res.data.total
}
load()
</script>
