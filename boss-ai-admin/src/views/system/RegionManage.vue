<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="load">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="名称/代码" @keyup.enter="load" /></el-form-item>
        <el-form-item label="层级">
          <el-select v-model="query.level" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.regionLevel" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">省市区树形展示</span>
      <el-button v-if="store.hasPerm('system:region:edit')" type="primary" @click="openEdit(null)">新增地区</el-button>
    </div>
    <el-table height="100%" :data="tree" v-loading="loading" border size="small" row-key="code" :tree-props="{ children: 'children' }">
      <el-table-column prop="code" label="区划代码" width="120" />
      <el-table-column prop="parentCode" label="上级代码" width="110" />
      <el-table-column prop="name" label="名称" min-width="160" />
      <el-table-column label="层级" width="75"><template #default="{ row }"><StatusTag :options="opt.regionLevel" :value="row.level" /></template></el-table-column>
      <el-table-column prop="pinyin" label="拼音" width="130" />
      <el-table-column label="热点" width="65"><template #default="{ row }"><StatusTag :options="opt.hot" :value="row.hot" /></template></el-table-column>
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:region:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleHot(row)">{{ Number(row.hot) === 1 ? '取消热点' : '设为热点' }}</el-button>
            <el-button link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.edit ? '编辑地区' : '新增地区'" size="520px">
    <el-form label-width="90px">
      <el-form-item label="区划代码"><el-input v-model="form.code" :disabled="form.edit" /></el-form-item>
      <el-form-item label="上级代码">
        <el-select v-model="form.parentCode" filterable style="width: 100%">
          <el-option value="0" label="0（顶级）" />
          <el-option v-for="r in flatOptions" :key="r.code" :value="r.code" :label="`${r.name}（${r.code}）`" />
        </el-select>
      </el-form-item>
      <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="层级">
        <el-select v-model="form.level" style="width: 100%">
          <el-option v-for="o in opt.regionLevel" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="拼音"><el-input v-model="form.pinyin" /></el-form-item>
      <el-form-item label="热点">
        <el-select v-model="form.hot" style="width: 120px">
          <el-option v-for="o in opt.hot" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const loading = ref(false)
const saving = ref(false)
const tree = ref<any[]>([])
const query = reactive<any>({ keyword: '', level: '' })

function flatten(list: any[]): any[] {
  const out: any[] = []
  for (const r of list || []) {
    out.push(r)
    if (r.children) out.push(...flatten(r.children))
  }
  return out
}
const flatOptions = computed(() => flatten(tree.value))

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (query.keyword) params.keyword = query.keyword
    if (query.level !== '' && query.level !== null && query.level !== undefined) params.level = query.level
    const res: any = await adminApi.system.regions(params)
    tree.value = Array.isArray(res) ? res : []
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.level = ''
  load()
}

const editVisible = ref(false)
const form = reactive<any>({ edit: false, code: '', parentCode: '0', name: '', level: 1, pinyin: '', hot: 0, status: 0 })
function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      edit: true, code: row.code, parentCode: row.parentCode || '0', name: row.name, level: Number(row.level || 1),
      pinyin: row.pinyin || '', hot: Number(row.hot || 0), status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, { edit: false, code: '', parentCode: '0', name: '', level: 1, pinyin: '', hot: 0, status: 0 })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.code || !form.name) {
    ElMessage.warning('请填写区划代码和名称')
    return
  }
  saving.value = true
  try {
    if (form.edit) {
      await adminApi.system.updateRegion(form.code, {
        parentCode: form.parentCode || '0', name: form.name, pinyin: form.pinyin || '',
        hot: Number(form.hot), status: Number(form.status)
      })
    } else {
      await adminApi.system.createRegion({
        code: form.code, parentCode: form.parentCode || '0', name: form.name, level: Number(form.level),
        pinyin: form.pinyin || '', hot: Number(form.hot), status: Number(form.status)
      })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleHot(row: any) {
  const next = Number(row.hot) === 1 ? 0 : 1
  await adminApi.system.regionHot({ code: row.code, hot: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除地区「${row.name}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteRegion(row.code)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
