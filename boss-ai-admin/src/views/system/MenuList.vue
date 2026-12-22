<template>
  <el-card>
    <div class="toolbar">
      <span class="page-title">菜单管理</span>
      <el-button v-if="store.hasPerm('system:menu:edit')" type="primary" @click="openEdit(null)">新增菜单</el-button>
    </div>
    <el-table height="100%" :data="tree" v-loading="loading" border size="small" row-key="id" default-expand-all
      :tree-props="{ children: 'children' }">
      <el-table-column prop="name" label="名称" min-width="160" />
      <el-table-column label="类型" width="75"><template #default="{ row }"><StatusTag :options="opt.menuType" :value="row.menuType" /></template></el-table-column>
      <el-table-column prop="path" label="路由" width="130" />
      <el-table-column prop="component" label="组件" min-width="170" />
      <el-table-column prop="perms" label="权限标识" min-width="170" />
      <el-table-column prop="icon" label="图标" width="70" />
      <el-table-column prop="sort" label="排序" width="60" />
      <el-table-column label="可见" width="75"><template #default="{ row }"><StatusTag :options="opt.visible" :value="row.visible" /></template></el-table-column>
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:menu:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑菜单' : '新增菜单'" size="560px">
    <el-form label-width="90px">
      <el-form-item label="上级菜单">
        <el-select v-model="form.parentId" style="width: 100%">
          <el-option :value="0" label="顶级" />
          <el-option v-for="m in flatOptions" :key="m.id" :value="Number(m.id)" :label="`${'　'.repeat(Math.max(0, Number(m.level || 1) - 1))}${m.name}`" />
        </el-select>
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="form.menuType" style="width: 100%">
          <el-option v-for="o in opt.menuType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="路由"><el-input v-model="form.path" /></el-form-item>
      <el-form-item label="组件"><el-input v-model="form.component" placeholder="如 user/seeker/index" /></el-form-item>
      <el-form-item label="权限标识"><el-input v-model="form.perms" /></el-form-item>
      <el-form-item label="图标"><el-input v-model="form.icon" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
      <el-form-item label="可见">
        <el-select v-model="form.visible" style="width: 120px">
          <el-option v-for="o in opt.visible" :key="o.value" :value="o.value" :label="o.label" />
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
const flatOptions = ref<any[]>([])

function flatten(list: any[], level = 1): any[] {
  const out: any[] = []
  for (const m of list || []) {
    out.push({ ...m, level })
    if (m.children) out.push(...flatten(m.children, level + 1))
  }
  return out
}

const flat = computed(() => flatten(tree.value))

async function load() {
  loading.value = true
  try {
    const res: any = await adminApi.system.menus()
    tree.value = Array.isArray(res) ? res : []
    flatOptions.value = flat.value
  } finally {
    loading.value = false
  }
}

const editVisible = ref(false)
const form = reactive<any>({
  id: null, parentId: 0, menuType: 2, name: '', path: '', component: '', perms: '', icon: '', sort: 0, visible: 0, status: 0
})

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, parentId: Number(row.parentId || 0), menuType: Number(row.menuType || 2), name: row.name || '',
      path: row.path || '', component: row.component || '', perms: row.perms || '', icon: row.icon || '',
      sort: Number(row.sort || 0), visible: Number(row.visible ?? 0), status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, { id: null, parentId: 0, menuType: 2, name: '', path: '', component: '', perms: '', icon: '', sort: 0, visible: 0, status: 0 })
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
      parentId: Number(form.parentId || 0), menuType: Number(form.menuType), name: form.name,
      path: form.path || '', component: form.component || '', perms: form.perms || '', icon: form.icon || '',
      sort: Number(form.sort || 0), visible: Number(form.visible), status: Number(form.status)
    }
    if (form.id) await adminApi.system.updateMenu(form.id, body)
    else await adminApi.system.createMenu(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
    store.fetchMe().catch(() => {})
  } finally {
    saving.value = false
  }
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除菜单「${row.name}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteMenu(row.id)
  ElMessage.success('已删除')
  load()
  store.fetchMe().catch(() => {})
}

onMounted(load)
</script>
