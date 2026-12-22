<template>
  <div class="dict-page">
    <el-card>
      <template #header><span class="page-title">字典类型</span></template>
      <div class="filter-bar">
        <el-form inline @submit.prevent="typeList.search">
          <el-form-item label="关键词"><el-input v-model="typeQuery.keyword" clearable placeholder="类型/名称" @keyup.enter="typeList.search" /></el-form-item>
          <el-form-item>
            <el-button type="primary" @click="typeList.search">查询</el-button>
            <el-button @click="typeList.reset">重置</el-button>
          </el-form-item>
        </el-form>
        <el-button v-if="store.hasPerm('system:dict:edit')" type="primary" @click="openTypeEdit(null)">新增类型</el-button>
      </div>
      <el-table height="100%" :data="typeList.list.value" v-loading="typeList.loading.value" border size="small" highlight-current-row
        @current-change="onSelectType">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="dictType" label="字典类型" width="160" />
        <el-table-column prop="dictName" label="类型名称" width="140" />
        <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
        <el-table-column prop="remark" label="备注" min-width="180" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <template v-if="store.hasPerm('system:dict:edit')">
              <el-button link type="primary" @click.stop="openTypeEdit(row)">编辑</el-button>
              <el-button link type="danger" @click.stop="onDeleteType(row)">删除</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="typeQuery.pageNum" v-model:page-size="typeQuery.pageSize" :total="typeList.total.value"
          :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @current-change="typeList.load" @size-change="typeList.search" />
      </div>
    </el-card>

    <el-card class="mt12">
      <template #header><span class="page-title">字典项{{ selectedType ? `（${selectedType}）` : '' }}</span></template>
      <div class="filter-bar">
        <el-form inline @submit.prevent="itemList.search">
          <el-form-item label="关键词"><el-input v-model="itemQuery.keyword" clearable placeholder="标签/值" @keyup.enter="itemList.search" /></el-form-item>
          <el-form-item>
            <el-button type="primary" @click="itemList.search">查询</el-button>
          </el-form-item>
        </el-form>
        <el-button v-if="store.hasPerm('system:dict:edit')" type="primary" :disabled="!selectedType" @click="openItemEdit(null)">新增字典项</el-button>
      </div>
      <el-table height="100%" :data="itemList.list.value" v-loading="itemList.loading.value" border size="small">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="dictType" label="字典类型" width="140" />
        <el-table-column prop="dictValue" label="值" width="130" />
        <el-table-column prop="dictLabel" label="标签" width="140" />
        <el-table-column prop="sort" label="排序" width="65" />
        <el-table-column prop="extra" label="扩展" min-width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <template v-if="store.hasPerm('system:dict:edit')">
              <el-button link type="primary" @click="openItemEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="onDeleteItem(row)">删除</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="itemQuery.pageNum" v-model:page-size="itemQuery.pageSize" :total="itemList.total.value"
          :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @current-change="itemList.load" @size-change="itemList.search" />
      </div>
    </el-card>

    <el-drawer append-to-body v-model="typeVisible" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" size="460px">
      <el-form label-width="80px">
        <el-form-item label="类型"><el-input v-model="typeForm.dictType" :disabled="!!typeForm.id" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="typeForm.dictName" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="typeForm.status" style="width: 100%">
            <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="typeForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitType">确定</el-button>
      </template>
    </el-drawer>

    <el-drawer append-to-body v-model="itemVisible" :title="itemForm.id ? '编辑字典项' : '新增字典项'" size="460px">
      <el-form label-width="80px">
        <el-form-item label="类型"><el-input v-model="itemForm.dictType" disabled /></el-form-item>
        <el-form-item label="值"><el-input v-model="itemForm.dictValue" :disabled="!!itemForm.id" /></el-form-item>
        <el-form-item label="标签"><el-input v-model="itemForm.dictLabel" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="itemForm.sort" :min="0" /></el-form-item>
        <el-form-item label="扩展"><el-input v-model="itemForm.extra" placeholder="JSON 或文本，可选" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="itemForm.status" style="width: 100%">
            <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitItem">确定</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { opt } from '@/utils/options'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const typeList = useList<any>((p) => adminApi.system.dictTypes(p))
const { query: typeQuery } = typeList

const selectedType = ref('')
const itemList = useList<any>((p) => adminApi.system.dictItems(p), {}, false)
const { query: itemQuery } = itemList

function onSelectType(row: any) {
  if (!row) return
  selectedType.value = row.dictType
  itemQuery.dictType = row.dictType
  itemQuery.pageNum = 1
  itemList.load()
}

watch(
  () => typeList.list.value,
  (rows) => {
    if (!selectedType.value && rows && rows.length) onSelectType(rows[0])
  }
)

const saving = ref(false)

const typeVisible = ref(false)
const typeForm = reactive<any>({ id: null, dictType: '', dictName: '', status: 0, remark: '' })
function openTypeEdit(row: any) {
  if (row) Object.assign(typeForm, { id: row.id, dictType: row.dictType, dictName: row.dictName, status: Number(row.status ?? 0), remark: row.remark || '' })
  else Object.assign(typeForm, { id: null, dictType: '', dictName: '', status: 0, remark: '' })
  typeVisible.value = true
}
async function submitType() {
  if (!typeForm.dictType || !typeForm.dictName) {
    ElMessage.warning('请填写类型和名称')
    return
  }
  saving.value = true
  try {
    const body: any = { dictName: typeForm.dictName, status: Number(typeForm.status), remark: typeForm.remark || '' }
    if (typeForm.id) await adminApi.system.updateDictType(typeForm.id, body)
    else await adminApi.system.createDictType({ dictType: typeForm.dictType, ...body })
    ElMessage.success('保存成功')
    typeVisible.value = false
    typeList.load()
  } finally {
    saving.value = false
  }
}
async function onDeleteType(row: any) {
  await ElMessageBox.confirm(`确定删除字典类型「${row.dictType}」及其字典项吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteDictType(row.id)
  ElMessage.success('已删除')
  if (selectedType.value === row.dictType) {
    selectedType.value = ''
    itemList.list.value = []
    itemList.total.value = 0
  }
  typeList.load()
}

const itemVisible = ref(false)
const itemForm = reactive<any>({ id: null, dictType: '', dictValue: '', dictLabel: '', sort: 0, extra: '', status: 0 })
function openItemEdit(row: any) {
  if (row) {
    Object.assign(itemForm, {
      id: row.id, dictType: row.dictType, dictValue: row.dictValue, dictLabel: row.dictLabel || '',
      sort: Number(row.sort || 0), extra: row.extra ?? '', status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(itemForm, { id: null, dictType: selectedType.value, dictValue: '', dictLabel: '', sort: 0, extra: '', status: 0 })
  }
  itemVisible.value = true
}
async function submitItem() {
  if (!itemForm.dictValue || !itemForm.dictLabel) {
    ElMessage.warning('请填写值和标签')
    return
  }
  saving.value = true
  try {
    const extra = typeof itemForm.extra === 'object' ? JSON.stringify(itemForm.extra) : itemForm.extra
    const body: any = { dictLabel: itemForm.dictLabel, sort: Number(itemForm.sort || 0), extra: extra || '', status: Number(itemForm.status) }
    if (itemForm.id) await adminApi.system.updateDictItem(itemForm.id, body)
    else await adminApi.system.createDictItem({ dictType: itemForm.dictType, dictValue: itemForm.dictValue, ...body })
    ElMessage.success('保存成功')
    itemVisible.value = false
    itemList.load()
  } finally {
    saving.value = false
  }
}
async function onDeleteItem(row: any) {
  await ElMessageBox.confirm('确定删除该字典项吗？', '提示', { type: 'warning' })
  await adminApi.system.deleteDictItem(row.id)
  ElMessage.success('已删除')
  itemList.load()
}
</script>
