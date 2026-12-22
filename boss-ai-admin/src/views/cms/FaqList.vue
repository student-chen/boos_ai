<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="分类"><el-input v-model="query.category" clearable style="width: 120px" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="问题/答案" @keyup.enter="search" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('cms:faq:edit')" type="primary" @click="openEdit(null)">新增 FAQ</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="category" label="分类" width="100" />
      <el-table-column prop="question" label="问题" min-width="180" show-overflow-tooltip />
      <el-table-column prop="answer" label="答案" min-width="220" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="60" />
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('cms:faq:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑 FAQ' : '新增 FAQ'" size="560px">
    <el-form label-width="80px">
      <el-form-item label="分类"><el-input v-model="form.category" /></el-form-item>
      <el-form-item label="问题"><el-input v-model="form.question" /></el-form-item>
      <el-form-item label="答案"><el-input v-model="form.answer" type="textarea" :rows="5" /></el-form-item>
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
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.cms.faqs(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, category: '', question: '', answer: '', sort: 0, status: 0 })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, category: row.category || '', question: row.question, answer: row.answer,
      sort: Number(row.sort || 0), status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, { id: null, category: '', question: '', answer: '', sort: 0, status: 0 })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.question || !form.answer) {
    ElMessage.warning('请填写问题和答案')
    return
  }
  saving.value = true
  try {
    const body: any = {
      category: form.category || '', question: form.question, answer: form.answer,
      sort: Number(form.sort || 0), status: Number(form.status)
    }
    if (form.id) await adminApi.cms.updateFaq(form.id, body)
    else await adminApi.cms.createFaq(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除该 FAQ 吗？`, '提示', { type: 'warning' })
  await adminApi.cms.deleteFaq(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
