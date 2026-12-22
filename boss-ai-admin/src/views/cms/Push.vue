<template>
  <el-card>
    <div class="toolbar">
      <span class="page-title">推送任务（落库持久化，支持定时发送与送达统计）</span>
      <el-button v-if="store.hasPerm('cms:push:send')" type="primary" @click="openSend">发起推送</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column type="expand">
        <template #default="{ row }">
          <div style="padding: 8px 16px">
            <div class="section-title" style="margin-top: 0">受众</div>
            <pre class="pre-box">{{ JSON.stringify(row.audience || {}, null, 2) }}</pre>
            <div class="section-title">推送结果</div>
            <pre class="pre-box">{{ JSON.stringify(row.result || {}, null, 2) }}</pre>
            <template v-if="row.errorMsg">
              <div class="section-title">失败原因</div>
              <pre class="pre-box">{{ row.errorMsg }}</pre>
            </template>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="状态" width="85"><template #default="{ row }"><StatusTag :options="opt.pushTaskStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="title" label="标题" min-width="140" />
      <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
      <el-table-column label="受众" width="95"><template #default="{ row }"><StatusTag :options="opt.pushAudience" :value="row.audienceType" /></template></el-table-column>
      <el-table-column label="渠道" width="130">
        <template #default="{ row }">
          <el-tag v-for="c in row.channels || []" :key="c" size="small" style="margin-right: 4px">{{ labelOf(opt.pushChannel, c) }}</el-tag>
          <span v-if="!(row.channels || []).length">-</span>
        </template>
      </el-table-column>
      <el-table-column label="送达" width="130">
        <template #default="{ row }">
          <span v-if="Number(row.status) === 1">受众 {{ row.audienceCount ?? 0 }} · 站内 {{ row.inAppCount ?? 0 }} · Push {{ row.pushCount ?? 0 }}</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column prop="scheduleAt" label="定时发送" width="150" />
      <el-table-column prop="sentAt" label="发送时间" width="150" />
      <el-table-column prop="operatorId" label="操作人" width="75" />
      <el-table-column prop="createdAt" label="创建时间" width="150" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看结果</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="sendVisible" title="发起推送" size="560px">
    <el-form label-width="90px">
      <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
      <el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="4" /></el-form-item>
      <el-form-item label="受众类型">
        <el-select v-model="form.audienceType" style="width: 100%">
          <el-option v-for="o in opt.pushAudience" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="form.audienceType === 'ids'" label="用户ID">
        <el-input v-model="form.ids" placeholder="多个用逗号分隔，如 5,2" />
      </el-form-item>
      <el-form-item v-if="form.audienceType === 'user' || form.audienceType === 'recruiter'" label="角色筛选">
        <el-select v-model="form.role" clearable placeholder="全部" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="渠道">
        <el-checkbox-group v-model="form.channels">
          <el-checkbox :value="1">站内信</el-checkbox>
          <el-checkbox :value="2">Push</el-checkbox>
        </el-checkbox-group>
      </el-form-item>
      <el-form-item label="定时发送"><el-date-picker v-model="form.scheduleAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="留空立即发送" style="width: 100%" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="sendVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitSend">发送</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="detailVisible" title="推送结果" size="560px">
    <div class="section-title" style="margin-top: 0">受众</div>
    <pre class="pre-box">{{ JSON.stringify(current?.audience || {}, null, 2) }}</pre>
    <div class="section-title">结果</div>
    <pre class="pre-box">{{ JSON.stringify(current?.result || {}, null, 2) }}</pre>
    <template v-if="current?.errorMsg">
      <div class="section-title">失败原因</div>
      <pre class="pre-box">{{ current?.errorMsg }}</pre>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { labelOf, opt } from '@/utils/options'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search } = useList<any>((p) => adminApi.cms.pushTasks(p))

const saving = ref(false)
const sendVisible = ref(false)
const form = reactive<any>({ title: '', content: '', audienceType: 'all', ids: '', role: '', channels: [1], scheduleAt: '' })

function openSend() {
  Object.assign(form, { title: '', content: '', audienceType: 'all', ids: '', role: '', channels: [1], scheduleAt: '' })
  sendVisible.value = true
}

async function submitSend() {
  if (!form.title || !form.content) {
    ElMessage.warning('请填写标题和内容')
    return
  }
  const audience: any = { type: form.audienceType }
  if (form.audienceType === 'ids') {
    const ids = String(form.ids).split(/[,，\s]+/).filter(Boolean).map((x) => Number(x)).filter((n) => Number.isFinite(n) && n > 0)
    if (!ids.length) {
      ElMessage.warning('请填写有效的用户ID')
      return
    }
    audience.ids = ids
  }
  if (form.role !== '' && form.role !== null && form.role !== undefined) audience.role = Number(form.role)
  saving.value = true
  try {
    const body: any = { title: form.title, content: form.content, audience, channels: form.channels }
    if (form.scheduleAt) body.scheduleAt = form.scheduleAt
    await adminApi.cms.createPushTask(body)
    ElMessage.success('推送任务已提交')
    sendVisible.value = false
    search()
  } finally {
    saving.value = false
  }
}

const detailVisible = ref(false)
const current = ref<any>(null)
function openDetail(row: any) {
  current.value = row
  detailVisible.value = true
}
</script>
