<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="用户ID"><el-input v-model="query.userId" clearable style="width: 90px" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.userRole" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="资产类型">
          <el-select v-model="query.assetType" clearable placeholder="全部" style="width: 130px">
            <el-option v-for="o in opt.assetType" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务类型"><el-input v-model="query.bizType" clearable style="width: 130px" /></el-form-item>
        <el-form-item label="业务ID"><el-input v-model="query.bizId" clearable style="width: 90px" /></el-form-item>
        <el-form-item label="时间">
          <el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <span style="margin: 0 4px">-</span>
          <el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.isSuper" type="primary" @click="openAdjust">后台调整</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="65" />
      <el-table-column prop="userId" label="用户ID" width="75" />
      <el-table-column label="角色" width="75"><template #default="{ row }"><StatusTag :options="opt.userRole" :value="row.userRole" /></template></el-table-column>
      <el-table-column label="资产类型" width="100"><template #default="{ row }"><StatusTag :options="opt.assetType" :value="row.assetType" /></template></el-table-column>
      <el-table-column prop="changeAmount" label="变动" width="80" />
      <el-table-column prop="balanceAfter" label="变动后余额" width="95" />
      <el-table-column prop="bizType" label="业务类型" width="140" />
      <el-table-column prop="bizId" label="业务ID" width="80" />
      <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
      <el-table-column label="时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total" :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next" @current-change="load" @size-change="search" />
    </div>
  </el-card>

  <el-drawer append-to-body v-model="adjustVisible" title="后台调整资产" size="460px">
    <el-form label-width="90px">
      <el-form-item label="用户ID"><el-input v-model="adjustForm.userId" /></el-form-item>
      <el-form-item label="用户角色">
        <el-select v-model="adjustForm.userRole" style="width: 100%">
          <el-option v-for="o in opt.userRole" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="资产类型">
        <el-select v-model="adjustForm.assetType" style="width: 100%">
          <el-option v-for="o in opt.assetType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="变动数量">
        <el-input-number v-model="adjustForm.changeAmount" :step="1" />
        <span class="muted" style="margin-left: 8px">正数增加，负数扣减</span>
      </el-form-item>
      <el-form-item label="备注"><el-input v-model="adjustForm.remark" type="textarea" :rows="3" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="adjustVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitAdjust">确定</el-button>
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
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.trade.assetLogs(p))

const saving = ref(false)
const adjustVisible = ref(false)
const adjustForm = reactive<any>({ userId: '', userRole: 1, assetType: 1, changeAmount: 0, remark: '' })

function openAdjust() {
  Object.assign(adjustForm, { userId: '', userRole: 1, assetType: 1, changeAmount: 0, remark: '' })
  adjustVisible.value = true
}

async function submitAdjust() {
  if (!adjustForm.userId || !adjustForm.changeAmount || !adjustForm.remark) {
    ElMessage.warning('请填写完整，变动数量不能为 0')
    return
  }
  saving.value = true
  try {
    await adminApi.trade.adjustAsset({
      userId: Number(adjustForm.userId),
      userRole: Number(adjustForm.userRole),
      assetType: Number(adjustForm.assetType),
      changeAmount: Number(adjustForm.changeAmount),
      remark: adjustForm.remark
    })
    ElMessage.success('调整成功')
    adjustVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
</script>
