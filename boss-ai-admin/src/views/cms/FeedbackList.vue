<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.feedbackStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.userRole" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="内容" @keyup.enter="search" /></el-form-item>
        <el-form-item label="时间">
          <el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <span style="margin: 0 4px">-</span>
          <el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar"><span class="muted">共 {{ total }} 条</span></div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="userId" label="用户ID" width="70" />
      <el-table-column label="角色" width="75"><template #default="{ row }"><StatusTag :options="opt.userRole" :value="row.userRole" /></template></el-table-column>
      <el-table-column prop="content" label="反馈内容" min-width="200" show-overflow-tooltip />
      <el-table-column prop="contact" label="联系方式" width="120" />
      <el-table-column label="图片" width="60"><template #default="{ row }">{{ parseJson(row.images, []).length }}</template></el-table-column>
      <el-table-column label="状态" width="85"><template #default="{ row }"><StatusTag :options="opt.feedbackStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="reply" label="回复" min-width="160" show-overflow-tooltip />
      <el-table-column label="回复时间" width="150"><template #default="{ row }">{{ shortTime(row.repliedAt) }}</template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button link type="primary" @click="openReply(row)">回复</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="detailVisible" title="反馈详情" size="560px">
    <el-descriptions v-if="current" :column="1" border size="small">
      <el-descriptions-item label="用户">{{ current.userId }}（{{ labelOf(opt.userRole, current.userRole) }}）</el-descriptions-item>
      <el-descriptions-item label="内容">{{ current.content }}</el-descriptions-item>
      <el-descriptions-item label="联系方式">{{ current.contact || '-' }}</el-descriptions-item>
      <el-descriptions-item label="图片">
        <div v-for="(img, i) in parseJson(current.images, [])" :key="i">
          <a :href="img" target="_blank" rel="noopener">{{ img }}</a>
        </div>
        <span v-if="!parseJson(current.images, []).length">-</span>
      </el-descriptions-item>
      <el-descriptions-item label="状态"><StatusTag :options="opt.feedbackStatus" :value="current.status" /></el-descriptions-item>
      <el-descriptions-item label="回复">{{ current.reply || '-' }}</el-descriptions-item>
      <el-descriptions-item label="回复时间">{{ current.repliedAt || '-' }}</el-descriptions-item>
      <el-descriptions-item label="提交时间">{{ current.createdAt }}</el-descriptions-item>
    </el-descriptions>
  </el-drawer>

  <el-drawer append-to-body v-model="replyVisible" title="回复反馈" size="480px">
    <el-form label-width="70px">
      <el-form-item label="内容">{{ current?.content }}</el-form-item>
      <el-form-item label="回复"><el-input v-model="replyText" type="textarea" :rows="4" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="replyVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitReply">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { labelOf, opt } from '@/utils/options'
import { parseJson, shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.user.feedback(p))

const current = ref<any>(null)
const detailVisible = ref(false)
function openDetail(row: any) {
  current.value = row
  detailVisible.value = true
}

const replyVisible = ref(false)
const replyText = ref('')
const saving = ref(false)
function openReply(row: any) {
  current.value = row
  replyText.value = row.reply || ''
  replyVisible.value = true
}
async function submitReply() {
  if (!replyText.value.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  saving.value = true
  try {
    await adminApi.user.replyFeedback(current.value.id, { reply: replyText.value })
    ElMessage.success('回复成功')
    replyVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
