<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="平台">
          <el-select v-model="query.platform" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="o in opt.platform" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('system:version:edit')" type="primary" @click="openEdit(null)">新增版本</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="平台" width="90"><template #default="{ row }"><StatusTag :options="opt.platform" :value="row.platform" /></template></el-table-column>
      <el-table-column prop="versionName" label="版本名" width="110" />
      <el-table-column prop="versionCode" label="版本号" width="80" />
      <el-table-column prop="downloadUrl" label="下载地址" min-width="180" show-overflow-tooltip />
      <el-table-column label="强制更新" width="90"><template #default="{ row }"><StatusTag :options="opt.forceUpdate" :value="row.forceUpdate" /></template></el-table-column>
      <el-table-column prop="releaseNote" label="更新说明" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="发布时间" width="150"><template #default="{ row }">{{ shortTime(row.publishedAt) }}</template></el-table-column>
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:version:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '下线' : '上线' }}</el-button>
            <el-button link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑版本' : '新增版本'" size="520px">
    <el-form label-width="90px">
      <el-form-item label="平台">
        <el-select v-model="form.platform" :disabled="!!form.id" style="width: 100%">
          <el-option v-for="o in opt.platform" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="版本名"><el-input v-model="form.versionName" placeholder="如 1.0.0" /></el-form-item>
      <el-form-item label="版本号"><el-input-number v-model="form.versionCode" :min="1" /></el-form-item>
      <el-form-item label="下载地址"><el-input v-model="form.downloadUrl" /></el-form-item>
      <el-form-item label="强制更新">
        <el-select v-model="form.forceUpdate" style="width: 120px">
          <el-option v-for="o in opt.forceUpdate" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="更新说明"><el-input v-model="form.releaseNote" type="textarea" :rows="3" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 120px">
          <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.appVersions(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, platform: 'android', versionName: '', versionCode: 1, downloadUrl: '', forceUpdate: 0, releaseNote: '', status: 0 })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, platform: row.platform, versionName: row.versionName || '', versionCode: Number(row.versionCode || 1),
      downloadUrl: row.downloadUrl || '', forceUpdate: Number(row.forceUpdate || 0), releaseNote: row.releaseNote || '', status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, { id: null, platform: 'android', versionName: '', versionCode: 1, downloadUrl: '', forceUpdate: 0, releaseNote: '', status: 0 })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.versionName) {
    ElMessage.warning('请填写版本名')
    return
  }
  saving.value = true
  try {
    const body: any = {
      versionName: form.versionName, versionCode: Number(form.versionCode), downloadUrl: form.downloadUrl || '',
      forceUpdate: Number(form.forceUpdate), releaseNote: form.releaseNote || '', status: Number(form.status)
    }
    if (form.id) await adminApi.system.updateAppVersion(form.id, body)
    else await adminApi.system.createAppVersion({ platform: form.platform, ...body })
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.system.appVersionStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除版本「${row.platform} ${row.versionName}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteAppVersion(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
