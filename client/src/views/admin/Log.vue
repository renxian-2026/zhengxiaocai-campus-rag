<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="操作人/内容" style="width: 220px" clearable />
      <el-select v-model="roleType" clearable placeholder="角色" style="width: 140px">
        <el-option label="管理员" value="admin" />
        <el-option label="学生" value="user" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="operator" label="操作人" width="140" />
      <el-table-column prop="roleType" label="角色" width="90" />
      <el-table-column prop="module" label="模块" width="120" />
      <el-table-column prop="content" label="内容" />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column prop="createTime" label="时间" width="170" />
    </el-table>
    <div class="pager"><el-pagination background layout="total, prev, pager, next" :total="total" v-model:current-page="page" :page-size="size" @current-change="load" /></div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchLogs } from '../../api'
const keyword = ref('')
const roleType = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const load = async () => {
  const res = await fetchLogs({ page: page.value, size, keyword: keyword.value, role_type: roleType.value })
  list.value = res.data.records
  total.value = res.data.total
}
load()
</script>
