<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="热词" @keyup.enter="search" /></el-form-item>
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
      <el-button v-if="store.hasPerm('cms:hotword:edit')" type="primary" @click="openEdit(null)">新增热词</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="word" label="热词" min-width="160" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row, $index }">
          <template v-if="store.hasPerm('cms:hotword:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
            <el-button link :disabled="$index === 0" @click="move($index, -1)">上移</el-button>
            <el-button link :disabled="$index === list.length - 1" @click="move($index, 1)">下移</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑热词' : '新增热词'" size="420px">
    <el-form label-width="70px">
      <el-form-item label="热词"><el-input v-model="form.word" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 100%">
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.cms.hotWords(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, word: '', sort: 0, status: 0 })

function openEdit(row: any) {
  if (row) Object.assign(form, { id: row.id, word: row.word, sort: Number(row.sort || 0), status: Number(row.status ?? 0) })
  else Object.assign(form, { id: null, word: '', sort: 0, status: 0 })
  editVisible.value = true
}

async function submitEdit() {
  if (!form.word) {
    ElMessage.warning('请填写热词')
    return
  }
  saving.value = true
  try {
    const body: any = { word: form.word, sort: Number(form.sort || 0), status: Number(form.status) }
    if (form.id) await adminApi.cms.updateHotWord(form.id, body)
    else await adminApi.cms.createHotWord(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.cms.hotWordStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function move(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= list.value.length) return
  const ids = list.value.map((r: any) => r.id)
  const tmp = ids[index]
  ids[index] = ids[target]
  ids[target] = tmp
  await adminApi.cms.sortHotWords({ ids })
  ElMessage.success('排序已更新')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除热词「${row.word}」吗？`, '提示', { type: 'warning' })
  await adminApi.cms.deleteHotWord(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
