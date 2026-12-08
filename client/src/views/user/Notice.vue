<template>
  <div class="page-card">
    <h3>校园公告</h3>
    <el-timeline>
      <el-timeline-item v-for="n in list" :key="n.id" :timestamp="n.createTime">
        <el-link type="primary" @click="open(n.id)">{{ n.title }}</el-link>
        <span v-if="n.isTop" style="color:#e6a23c;margin-left:8px">置顶</span>
      </el-timeline-item>
    </el-timeline>
    <el-dialog v-model="visible" :title="detail.title" width="680px">
      <p>{{ detail.content }}</p>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { fetchNotices, fetchNoticeDetail } from '../../api'
const list = ref([])
const visible = ref(false)
const detail = ref({})
const load = async () => { list.value = (await fetchNotices({ page: 1, size: 20 })).data.records }
const open = async (id) => { detail.value = (await fetchNoticeDetail(id)).data; visible.value = true }
load()
</script>
