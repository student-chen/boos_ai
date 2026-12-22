<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="名称/编码" @keyup.enter="search" /></el-form-item>
        <el-form-item label="用户类型">
          <el-select v-model="query.userType" clearable placeholder="全部">
            <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="套餐类型">
          <el-select v-model="query.packageType" clearable placeholder="全部">
            <el-option v-for="o in opt.packageType" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部">
            <el-option v-for="o in opt.packageStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="含已删除">
          <el-select v-model="query.includeDeleted" clearable placeholder="否" style="width: 100px">
            <el-option :value="true" label="是" />
            <el-option :value="false" label="否" />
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
      <el-button v-if="store.hasPerm('trade:package:edit')" type="primary" @click="openEdit(null)">新增套餐</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="code" label="编码" width="130" />
      <el-table-column prop="name" label="名称" min-width="140" />
      <el-table-column label="用户类型" width="80"><template #default="{ row }"><StatusTag :options="opt.userRole" :value="row.userType" /></template></el-table-column>
      <el-table-column label="类型" width="90"><template #default="{ row }"><StatusTag :options="opt.packageType" :value="row.packageType" /></template></el-table-column>
      <el-table-column label="售价" width="90"><template #default="{ row }">{{ yuanUnit(row.price) }}</template></el-table-column>
      <el-table-column label="原价" width="90"><template #default="{ row }">{{ yuanUnit(row.originalPrice) }}</template></el-table-column>
      <el-table-column prop="durationDays" label="时长(天)" width="80" />
      <el-table-column prop="quantity" label="数量" width="60" />
      <el-table-column prop="sort" label="排序" width="60" />
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.packageStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="deleted" label="删除" width="60" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('trade:package:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '下架' : '上架' }}</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑套餐' : '新增套餐'" size="620px">
    <el-form label-width="100px">
      <el-form-item label="编码"><el-input v-model="form.code" :disabled="!!form.id" /></el-form-item>
      <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="用户类型">
        <el-select v-model="form.userType" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="套餐类型">
        <el-select v-model="form.packageType" style="width: 100%">
          <el-option v-for="o in opt.packageType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="售价(分)"><el-input-number v-model="form.price" :min="0" /></el-form-item>
      <el-form-item label="原价(分)"><el-input-number v-model="form.originalPrice" :min="0" /></el-form-item>
      <el-form-item label="时长(天)"><el-input-number v-model="form.durationDays" :min="0" /></el-form-item>
      <el-form-item label="数量"><el-input-number v-model="form.quantity" :min="0" /></el-form-item>
      <el-form-item label="权益配置">
        <el-input v-model="form.grantConfig" type="textarea" :rows="4" placeholder='JSON，例如 {"jobQuota":30,"coinPerDay":20}' />
      </el-form-item>
      <el-form-item label="图标"><el-input v-model="form.icon" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 100%">
          <el-option v-for="o in opt.packageStatus" :key="o.value" :value="o.value" :label="o.label" />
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
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import { yuanUnit } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.trade.packages(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({
  id: null, code: '', name: '', userType: 1, packageType: 1, price: 0, originalPrice: 0,
  durationDays: 0, quantity: 1, grantConfig: '', icon: '', description: '', sort: 0, status: 0
})

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, code: row.code, name: row.name, userType: Number(row.userType || 1),
      packageType: Number(row.packageType || 1), price: Number(row.price || 0),
      originalPrice: Number(row.originalPrice || 0), durationDays: Number(row.durationDays || 0),
      quantity: Number(row.quantity ?? 1),
      grantConfig: typeof row.grantConfig === 'string' ? row.grantConfig : row.grantConfig ? JSON.stringify(row.grantConfig) : '',
      icon: row.icon || '', description: row.description || '', sort: Number(row.sort || 0), status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, {
      id: null, code: '', name: '', userType: 1, packageType: 1, price: 0, originalPrice: 0,
      durationDays: 0, quantity: 1, grantConfig: '', icon: '', description: '', sort: 0, status: 0
    })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.code || !form.name) {
    ElMessage.warning('请填写编码和名称')
    return
  }
  let grantConfig: any = ''
  if (form.grantConfig && String(form.grantConfig).trim()) {
    try {
      grantConfig = JSON.parse(form.grantConfig)
    } catch {
      ElMessage.warning('权益配置不是合法 JSON')
      return
    }
  }
  saving.value = true
  try {
    const body: any = {
      code: form.code, name: form.name, userType: Number(form.userType), packageType: Number(form.packageType),
      price: Number(form.price), originalPrice: Number(form.originalPrice), durationDays: Number(form.durationDays),
      quantity: Number(form.quantity), grantConfig, icon: form.icon, description: form.description,
      sort: Number(form.sort), status: Number(form.status)
    }
    if (form.id) await adminApi.trade.updatePackage(form.id, body)
    else await adminApi.trade.createPackage(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.trade.packageStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}
</script>
