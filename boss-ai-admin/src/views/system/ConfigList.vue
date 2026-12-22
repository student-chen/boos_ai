<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="配置键/名称" @keyup.enter="search" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar"><span class="muted">共 {{ total }} 条 · 敏感配置脱敏显示为 ******</span></div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="configKey" label="配置键" min-width="190" />
      <el-table-column prop="configValue" label="配置值" min-width="180" show-overflow-tooltip />
      <el-table-column prop="configName" label="配置名称" width="160" />
      <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
      <el-table-column prop="updatedBy" label="更新人" width="80" />
      <el-table-column label="更新时间" width="150"><template #default="{ row }">{{ shortTime(row.updatedAt) }}</template></el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:config:edit')" link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" title="编辑参数配置" size="520px">
    <el-form label-width="90px">
      <el-form-item label="配置键"><el-input v-model="form.configKey" disabled /></el-form-item>
      <el-form-item label="配置值"><el-input v-model="form.configValue" type="textarea" :rows="3" /></el-form-item>
      <el-form-item label="配置名称"><el-input v-model="form.configName" disabled /></el-form-item>
      <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { shortTime } from '@/utils/format'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.configs(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ configKey: '', configValue: '', configName: '', remark: '' })

function openEdit(row: any) {
  Object.assign(form, {
    configKey: row.configKey, configValue: row.configValue ?? '', configName: row.configName || '', remark: row.remark || ''
  })
  editVisible.value = true
}

async function submitEdit() {
  saving.value = true
  try {
    await adminApi.system.saveConfig(form.configKey, { configValue: form.configValue, configName: form.configName, remark: form.remark })
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
