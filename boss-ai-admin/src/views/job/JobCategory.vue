<template>
  <el-card>
    <div class="toolbar">
      <span class="page-title">职位分类</span>
      <el-button v-if="store.hasPerm('job:category:edit')" type="primary" @click="openEdit(null)">新增分类</el-button>
    </div>
    <el-table height="100%" :data="flatList" v-loading="loading" border size="small" row-key="id" default-expand-all
      :tree-props="{ children: 'children' }">
      <el-table-column prop="name" label="名称" min-width="180" />
      <el-table-column prop="code" label="编码" width="140" />
      <el-table-column label="层级" width="70">
        <template #default="{ row }">{{ row.level === 1 ? '一级' : row.level === 2 ? '二级' : row.level }}</template>
      </el-table-column>
      <el-table-column prop="icon" label="图标" width="100" />
      <el-table-column prop="sort" label="排序" width="70" />
      <el-table-column label="状态" width="80"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('job:category:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
            <el-button link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑分类' : '新增分类'" size="460px">
    <el-form label-width="80px">
      <el-form-item label="上级分类">
        <el-select v-model="form.parentId" style="width: 100%">
          <el-option :value="0" label="无（一级分类）" />
          <el-option v-for="c in parentOptions" :key="c.id" :value="Number(c.id)" :label="c.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="编码"><el-input v-model="form.code" :disabled="!!form.id" placeholder="可选，唯一" /></el-form-item>
      <el-form-item label="层级">
        <el-select v-model="form.level" :disabled="!!form.id" style="width: 100%">
          <el-option :value="1" label="一级" />
          <el-option :value="2" label="二级" />
        </el-select>
      </el-form-item>
      <el-form-item label="图标"><el-input v-model="form.icon" /></el-form-item>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const loading = ref(false)
const saving = ref(false)
const flatList = ref<any[]>([])

function flatten(list: any[]): any[] {
  const out: any[] = []
  for (const m of list || []) {
    out.push(m)
    if (m.children) out.push(...flatten(m.children))
  }
  return out
}

const parentOptions = computed(() => flatList.value.filter((c) => Number(c.level) === 1))

async function loadTree() {
  loading.value = true
  try {
    const res: any = await adminApi.job.categories()
    flatList.value = Array.isArray(res) ? res : []
  } finally {
    loading.value = false
  }
}

const editVisible = ref(false)
const form = reactive<any>({ id: null, parentId: 0, name: '', code: '', level: 1, icon: '', sort: 0, status: 0 })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      parentId: Number(row.parentId || 0),
      name: row.name,
      code: row.code,
      level: Number(row.level || 1),
      icon: row.icon || '',
      sort: Number(row.sort || 0),
      status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, { id: null, parentId: 0, name: '', code: '', level: 1, icon: '', sort: 0, status: 0 })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.name) {
    ElMessage.warning('请填写名称')
    return
  }
  saving.value = true
  try {
    const body: any = {
      name: form.name,
      parentId: Number(form.parentId || 0),
      level: Number(form.level),
      icon: form.icon || '',
      sort: Number(form.sort || 0),
      status: Number(form.status)
    }
    if (!form.id && form.code) body.code = form.code
    if (form.id) await adminApi.job.updateCategory(form.id, body)
    else await adminApi.job.createCategory(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    loadTree()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.job.categoryStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  loadTree()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除分类「${row.name}」吗？`, '提示', { type: 'warning' })
  await adminApi.job.deleteCategory(row.id)
  ElMessage.success('已删除')
  loadTree()
}

onMounted(loadTree)
</script>
