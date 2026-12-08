<template>
  <div class="page-card">
    <h3>常见问题榜单</h3>
    <el-row :gutter="12" style="margin-bottom: 16px">
      <el-col :span="12" v-for="item in hot" :key="item.id">
        <el-card shadow="hover" @click="open(item.id)" style="cursor:pointer;margin-bottom:10px">
          <b>{{ item.question }}</b>
          <div class="meta">{{ item.categoryName }} · 浏览 {{ item.viewCount }}</div>
        </el-card>
      </el-col>
    </el-row>
    <el-table :data="list" style="width: 100%">
      <el-table-column prop="question" label="问题" />
      <el-table-column prop="categoryName" label="分类" width="140" />
      <el-table-column prop="viewCount" label="浏览" width="90" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }"><el-button text type="primary" @click="open(row.id)">查看</el-button></template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" :title="detail.question" width="640px">
      <p>{{ detail.answer }}</p>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchFaq, fetchHotFaq, fetchFaqDetail } from '../../api'
const hot = ref([])
const list = ref([])
const visible = ref(false)
const detail = ref({})
const load = async () => {
  hot.value = (await fetchHotFaq()).data
  list.value = (await fetchFaq({ page: 1, size: 20 })).data.records
}
const open = async (id) => {
  detail.value = (await fetchFaqDetail(id)).data
  visible.value = true
}
load()
</script>
<style scoped>
.meta { color: #8a97ad; margin-top: 6px; font-size: 13px; }
</style>
