<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="敏感词" @keyup.enter="search" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.wordType" clearable placeholder="全部">
            <el-option v-for="o in opt.wordType" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="动作">
          <el-select v-model="query.action" clearable placeholder="全部">
            <el-option v-for="o in opt.wordAction" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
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
      <div v-if="store.hasPerm('risk:sensitive:edit')" class="flex">
        <el-button @click="openImport">批量导入</el-button>
        <el-button type="primary" @click="openEdit(null)">新增敏感词</el-button>
      </div>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="word" label="敏感词" min-width="140" />
      <el-table-column label="类型" width="110"><template #default="{ row }"><StatusTag :options="opt.wordType" :value="row.wordType" /></template></el-table-column>
      <el-table-column label="动作" width="110"><template #default="{ row }"><StatusTag :options="opt.wordAction" :value="row.action" /></template></el-table-column>
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
      <el-table-column prop="createdBy" label="创建人" width="80" />
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('risk:sensitive:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑敏感词' : '新增敏感词'" size="460px">
    <el-form label-width="80px">
      <el-form-item label="敏感词"><el-input v-model="form.word" /></el-form-item>
      <el-form-item label="类型">
        <el-select v-model="form.wordType" style="width: 100%">
          <el-option v-for="o in opt.wordType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="动作">
        <el-select v-model="form.action" style="width: 100%">
          <el-option v-for="o in opt.wordAction" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 100%">
          <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="importVisible" title="批量导入敏感词" size="480px">
    <div class="muted mb8">每行一个：<code>词,类型,动作</code>（类型 1-5，动作 1-3，可只写词）</div>
    <el-input v-model="importText" type="textarea" :rows="8" placeholder="示例：加微信,4,2" />
    <div v-if="importResult" class="mt8">
      <el-alert :type="importResult.failedCount ? 'warning' : 'success'" :closable="false"
        :title="`共 ${importResult.total} 行，成功 ${importResult.success}，失败 ${importResult.failedCount}`" />
      <el-table v-if="(importResult.failed || []).length" :data="importResult.failed" border size="small" class="mt8">
        <el-table-column prop="line" label="行号" width="70" />
        <el-table-column prop="reason" label="原因" />
      </el-table>
    </div>
    <template #footer>
      <el-button @click="importVisible = false">关闭</el-button>
      <el-button type="primary" :loading="saving" @click="submitImport">开始导入</el-button>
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.risk.sensitiveWords(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, word: '', wordType: 1, action: 1, status: 0, remark: '' })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, word: row.word, wordType: Number(row.wordType || 1), action: Number(row.action || 1),
      status: Number(row.status ?? 0), remark: row.remark || ''
    })
  } else {
    Object.assign(form, { id: null, word: '', wordType: 1, action: 1, status: 0, remark: '' })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.word) {
    ElMessage.warning('请填写敏感词')
    return
  }
  saving.value = true
  try {
    const body: any = {
      word: form.word, wordType: Number(form.wordType), action: Number(form.action),
      status: Number(form.status), remark: form.remark || ''
    }
    if (form.id) await adminApi.risk.updateSensitiveWord(form.id, body)
    else await adminApi.risk.createSensitiveWord(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.risk.updateSensitiveWord(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除敏感词「${row.word}」吗？`, '提示', { type: 'warning' })
  await adminApi.risk.deleteSensitiveWord(row.id)
  ElMessage.success('已删除')
  load()
}

const importVisible = ref(false)
const importText = ref('')
const importResult = ref<any>(null)
function openImport() {
  importText.value = ''
  importResult.value = null
  importVisible.value = true
}
async function submitImport() {
  if (!importText.value.trim()) {
    ElMessage.warning('请输入导入内容')
    return
  }
  saving.value = true
  try {
    importResult.value = await adminApi.risk.importSensitiveWords({ text: importText.value })
    ElMessage.success('导入完成')
    load()
  } finally {
    saving.value = false
  }
}
</script>
