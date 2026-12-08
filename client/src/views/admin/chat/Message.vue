<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="消息内容" style="width: 220px" clearable />
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="sessionId" label="会话" width="90" />
      <el-table-column prop="role" label="角色" width="100" />
      <el-table-column prop="content" label="内容" show-overflow-tooltip />
      <el-table-column prop="durationMs" label="耗时ms" width="100" />
      <el-table-column prop="createTime" label="时间" width="170" />
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchAdminMessages } from '../../../api'
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const load = async () => {
  const res = await fetchAdminMessages({ page: page.value, size, keyword: keyword.value })
  list.value = res.data.records
  total.value = res.data.total
}
load()
</script>
