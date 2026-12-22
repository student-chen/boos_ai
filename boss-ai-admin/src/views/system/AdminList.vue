<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="账号/昵称" @keyup.enter="search" /></el-form-item>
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
      <el-button v-if="store.hasPerm('system:admin:edit')" type="primary" @click="openEdit(null)">新增管理员</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="username" label="账号" width="120" />
      <el-table-column prop="nickname" label="昵称" width="110" />
      <el-table-column prop="email" label="邮箱" min-width="150" />
      <el-table-column label="角色" min-width="160">
        <template #default="{ row }">
          <el-tag v-for="r in row.roles || []" :key="r.roleCode" size="small" style="margin-right: 4px">{{ r.roleName }}</el-tag>
          <span v-if="!(row.roles || []).length">-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="lastLoginIp" label="最近登录IP" width="130" />
      <el-table-column label="最近登录" width="150"><template #default="{ row }">{{ shortTime(row.lastLoginAt) }}</template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:admin:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="Number(row.id) !== 1" link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
            <el-button link type="primary" @click="openResetPwd(row)">重置密码</el-button>
            <el-button v-if="Number(row.id) !== 1" link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑管理员' : '新增管理员'" size="480px">
    <el-form label-width="80px">
      <el-form-item label="账号"><el-input v-model="form.username" :disabled="!!form.id" /></el-form-item>
      <el-form-item v-if="!form.id" label="密码"><el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" /></el-form-item>
      <el-form-item label="昵称"><el-input v-model="form.nickname" /></el-form-item>
      <el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item>
      <el-form-item label="角色">
        <el-select v-model="form.roleIds" multiple placeholder="选择角色" style="width: 100%">
          <el-option v-for="r in roleOptions" :key="r.id" :value="Number(r.id)" :label="r.roleName" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="pwdVisible" title="重置密码" size="420px">
    <el-form label-width="80px">
      <el-form-item label="账号">{{ pwdTarget?.username }}</el-form-item>
      <el-form-item label="新密码"><el-input v-model="newPassword" type="password" show-password placeholder="至少 6 位" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitResetPwd">确定</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.admins(p))

const roleOptions = ref<any[]>([])
async function loadRoles() {
  try {
    const res: any = await adminApi.system.roles({ pageNum: 1, pageSize: 100 })
    roleOptions.value = (res && res.list) || []
  } catch {
    roleOptions.value = []
  }
}

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, username: '', password: '', nickname: '', email: '', roleIds: [] })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, username: row.username, password: '', nickname: row.nickname || '',
      email: row.email || '', roleIds: (row.roles || []).map((r: any) => Number(r.id))
    })
  } else {
    Object.assign(form, { id: null, username: '', password: '', nickname: '', email: '', roleIds: [] })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.username) {
    ElMessage.warning('请填写账号')
    return
  }
  if (!form.id && (!form.password || form.password.length < 6)) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  saving.value = true
  try {
    const roleIds = form.roleIds.map((x: any) => Number(x))
    if (form.id) {
      await adminApi.system.updateAdmin(form.id, { nickname: form.nickname, email: form.email, roleIds })
    } else {
      await adminApi.system.createAdmin({ username: form.username, password: form.password, nickname: form.nickname, email: form.email, roleIds })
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
  await adminApi.system.adminStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

const pwdVisible = ref(false)
const pwdTarget = ref<any>(null)
const newPassword = ref('')
function openResetPwd(row: any) {
  pwdTarget.value = row
  newPassword.value = ''
  pwdVisible.value = true
}
async function submitResetPwd() {
  if (!newPassword.value || newPassword.value.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  saving.value = true
  try {
    await adminApi.system.adminPassword(pwdTarget.value.id, { password: newPassword.value })
    ElMessage.success('密码已重置')
    pwdVisible.value = false
  } finally {
    saving.value = false
  }
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除管理员「${row.username}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteAdmin(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(loadRoles)
</script>
