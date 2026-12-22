<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="角色编码/名称" @keyup.enter="search" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('system:role:edit')" type="primary" @click="openEdit(null)">新增角色</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="roleCode" label="角色编码" width="150" />
      <el-table-column prop="roleName" label="角色名称" width="130" />
      <el-table-column label="数据范围" width="110"><template #default="{ row }">{{ Number(row.dataScope) === 1 ? '全部数据' : '仅本人/自定义' }}</template></el-table-column>
      <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
      <el-table-column label="权限数" width="80"><template #default="{ row }">{{ (row.menuIds || []).length }}</template></el-table-column>
      <el-table-column prop="adminCount" label="管理员数" width="90" />
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:role:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
            <el-button v-if="row.roleCode !== 'SUPER_ADMIN'" link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑角色' : '新增角色'" size="560px">
    <el-form label-width="90px">
      <el-form-item label="角色编码"><el-input v-model="form.roleCode" :disabled="!!form.id" placeholder="如 AUDITOR" /></el-form-item>
      <el-form-item label="角色名称"><el-input v-model="form.roleName" /></el-form-item>
      <el-form-item label="数据范围">
        <el-select v-model="form.dataScope" style="width: 170px">
          <el-option :value="1" label="全部数据" />
          <el-option :value="2" label="仅本人/自定义" />
        </el-select>
      </el-form-item>
      <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="菜单权限">
        <div style="width: 100%; max-height: 320px; overflow: auto; border: 1px solid #dcdfe6; border-radius: 4px; padding: 6px">
          <el-tree ref="treeRef" :data="menuTree" show-checkbox node-key="id" default-expand-all
            :props="{ label: 'name', children: 'children' }" />
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { nextTick, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.roles(p))

const saving = ref(false)
const editVisible = ref(false)
const menuTree = ref<any[]>([])
const treeRef = ref<any>(null)
const form = reactive<any>({ id: null, roleCode: '', roleName: '', dataScope: 1, remark: '' })

async function loadMenus() {
  if (menuTree.value.length) return
  try {
    const res: any = await adminApi.system.menus()
    menuTree.value = Array.isArray(res) ? res : []
  } catch {
    menuTree.value = []
  }
}

async function openEdit(row: any) {
  await loadMenus()
  if (row) {
    Object.assign(form, {
      id: row.id, roleCode: row.roleCode, roleName: row.roleName, dataScope: Number(row.dataScope || 1),
      remark: row.remark || ''
    })
  } else {
    Object.assign(form, { id: null, roleCode: '', roleName: '', dataScope: 1, remark: '' })
  }
  editVisible.value = true
  await nextTick()
  const ids = row ? (row.menuIds || []).map((x: any) => Number(x)) : []
  if (treeRef.value) {
    treeRef.value.setCheckedKeys([])
    await nextTick()
    treeRef.value.setCheckedKeys(ids)
  }
}

async function submitEdit() {
  if (!form.roleCode || !form.roleName) {
    ElMessage.warning('请填写角色编码和名称')
    return
  }
  const checked = treeRef.value ? treeRef.value.getCheckedKeys() : []
  const half = treeRef.value ? treeRef.value.getHalfCheckedKeys() : []
  const menuIds = [...checked, ...half].map((x: any) => Number(x))
  saving.value = true
  try {
    if (form.id) {
      await adminApi.system.updateRole(form.id, { roleName: form.roleName, remark: form.remark, dataScope: Number(form.dataScope), menuIds })
    } else {
      await adminApi.system.createRole({ roleCode: form.roleCode, roleName: form.roleName, dataScope: Number(form.dataScope), remark: form.remark, menuIds })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.system.roleStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除角色「${row.roleName}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteRole(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
