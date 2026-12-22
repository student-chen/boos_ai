<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="模板编码"><el-input v-model="query.code" clearable style="width: 150px" /></el-form-item>
        <el-form-item label="渠道">
          <el-select v-model="query.channel" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.templateChannel" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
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
      <el-button v-if="store.hasPerm('system:template:edit')" type="primary" @click="openEdit(null)">新增模板</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="code" label="模板编码" width="180" />
      <el-table-column label="渠道" width="85"><template #default="{ row }"><StatusTag :options="opt.templateChannel" :value="row.channel" /></template></el-table-column>
      <el-table-column prop="titleTpl" label="标题模板" width="150" show-overflow-tooltip />
      <el-table-column prop="contentTpl" label="内容模板" min-width="220" show-overflow-tooltip />
      <el-table-column prop="thirdTplId" label="第三方模板ID" width="120" />
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column prop="remark" label="备注" width="120" show-overflow-tooltip />
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('system:template:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
            <el-button link type="success" @click="openTest(row)">测试</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑消息模板' : '新增消息模板'" size="600px">
    <el-form label-width="100px">
      <el-form-item label="模板编码"><el-input v-model="form.code" :disabled="!!form.id" /></el-form-item>
      <el-form-item label="渠道">
        <el-select v-model="form.channel" style="width: 100%">
          <el-option v-for="o in opt.templateChannel" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="标题模板"><el-input v-model="form.titleTpl" /></el-form-item>
      <el-form-item label="内容模板"><el-input v-model="form.contentTpl" type="textarea" :rows="4" placeholder="支持 ${变量} 占位" /></el-form-item>
      <el-form-item label="第三方模板ID"><el-input v-model="form.thirdTplId" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="form.status" style="width: 120px">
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

  <el-drawer append-to-body v-model="testVisible" title="测试发送模板" size="520px">
    <el-form label-width="100px">
      <el-form-item label="模板编码">{{ testTarget?.code }}（{{ labelOf(opt.templateChannel, testTarget?.channel) }}）</el-form-item>
      <el-form-item label="手机号"><el-input v-model="testForm.phone" placeholder="填写手机号走短信通道" /></el-form-item>
      <el-form-item label="用户ID"><el-input v-model="testForm.userId" placeholder="站内信/Push 接收用户，留空用当前管理员" /></el-form-item>
      <el-form-item label="用户角色">
        <el-select v-model="testForm.userRole" clearable placeholder="默认" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="变量(JSON)"><el-input v-model="testForm.variables" type="textarea" :rows="3" placeholder='如 {"code":"123456"}' /></el-form-item>
      <el-form-item v-if="testResult"><pre class="pre-box">{{ JSON.stringify(testResult, null, 2) }}</pre></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="testVisible = false">关闭</el-button>
      <el-button type="primary" :loading="saving" @click="submitTest">发送测试</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useList } from '@/composables/useList'
import { useAdminStore } from '@/stores/admin'
import { labelOf, opt } from '@/utils/options'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.system.templates(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, code: '', channel: 1, titleTpl: '', contentTpl: '', thirdTplId: '', status: 0, remark: '' })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, code: row.code, channel: Number(row.channel || 1), titleTpl: row.titleTpl || '',
      contentTpl: row.contentTpl || '', thirdTplId: row.thirdTplId || '', status: Number(row.status ?? 0), remark: row.remark || ''
    })
  } else {
    Object.assign(form, { id: null, code: '', channel: 1, titleTpl: '', contentTpl: '', thirdTplId: '', status: 0, remark: '' })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.code || !form.contentTpl) {
    ElMessage.warning('请填写模板编码和内容模板')
    return
  }
  saving.value = true
  try {
    const body: any = {
      titleTpl: form.titleTpl || '', contentTpl: form.contentTpl, thirdTplId: form.thirdTplId || '',
      status: Number(form.status), remark: form.remark || '', channel: Number(form.channel)
    }
    if (form.id) await adminApi.system.updateTemplate(form.id, body)
    else await adminApi.system.createTemplate({ code: form.code, ...body })
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.system.templateStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除模板「${row.code}」吗？`, '提示', { type: 'warning' })
  await adminApi.system.deleteTemplate(row.id)
  ElMessage.success('已删除')
  load()
}

const testVisible = ref(false)
const testTarget = ref<any>(null)
const testResult = ref<any>(null)
const testForm = reactive<any>({ phone: '', userId: '', userRole: '', variables: '' })
function openTest(row: any) {
  testTarget.value = row
  Object.assign(testForm, { phone: '', userId: '', userRole: '', variables: '' })
  testResult.value = null
  testVisible.value = true
}
async function submitTest() {
  let variables: any = undefined
  if (testForm.variables && String(testForm.variables).trim()) {
    try {
      variables = JSON.parse(testForm.variables)
    } catch {
      ElMessage.warning('变量不是合法 JSON')
      return
    }
  }
  saving.value = true
  try {
    const body: any = {}
    if (testForm.phone) body.phone = testForm.phone
    if (testForm.userId) body.userId = Number(testForm.userId)
    if (testForm.userRole !== '' && testForm.userRole !== null) body.userRole = Number(testForm.userRole)
    if (variables) body.variables = variables
    const res: any = await adminApi.system.testTemplate(testTarget.value.id, body)
    testResult.value = res || { sent: true }
    ElMessage.success('测试已发送')
  } finally {
    saving.value = false
  }
}
</script>
