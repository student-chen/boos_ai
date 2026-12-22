<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="位置"><el-input v-model="query.position" clearable placeholder="如 app_home" @keyup.enter="search" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option v-for="o in opt.enableStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="标题" @keyup.enter="search" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="toolbar">
      <span class="muted">共 {{ total }} 条</span>
      <el-button v-if="store.hasPerm('cms:banner:edit')" type="primary" @click="openEdit(null)">新增 Banner</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="title" label="标题" min-width="140" />
      <el-table-column prop="position" label="位置" width="110" />
      <el-table-column prop="imageUrl" label="图片" min-width="160" show-overflow-tooltip />
      <el-table-column label="跳转类型" width="100"><template #default="{ row }"><StatusTag :options="opt.bannerLinkType" :value="row.linkType" /></template></el-table-column>
      <el-table-column prop="linkValue" label="跳转值" width="120" show-overflow-tooltip />
      <el-table-column prop="cityCode" label="城市" width="80" />
      <el-table-column prop="sort" label="排序" width="60" />
      <el-table-column label="生效时间" width="150"><template #default="{ row }">{{ shortTime(row.startAt) }}</template></el-table-column>
      <el-table-column label="失效时间" width="150"><template #default="{ row }">{{ shortTime(row.endAt) }}</template></el-table-column>
      <el-table-column label="状态" width="75"><template #default="{ row }"><StatusTag :options="opt.enableStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <template v-if="store.hasPerm('cms:banner:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">{{ Number(row.status) === 0 ? '禁用' : '启用' }}</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑 Banner' : '新增 Banner'" size="560px">
    <el-form label-width="90px">
      <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
      <el-form-item label="位置"><el-input v-model="form.position" placeholder="如 app_home / home_top" /></el-form-item>
      <el-form-item label="图片地址"><el-input v-model="form.imageUrl" /></el-form-item>
      <el-form-item label="跳转类型">
        <el-select v-model="form.linkType" style="width: 100%">
          <el-option v-for="o in opt.bannerLinkType" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="跳转值"><el-input v-model="form.linkValue" :disabled="Number(form.linkType) === 0" placeholder="职位ID/企业ID/页面路径/文章ID" /></el-form-item>
      <el-form-item label="城市编码"><el-input v-model="form.cityCode" placeholder="留空表示全国" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
      <el-form-item label="生效时间"><el-date-picker v-model="form.startAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
      <el-form-item label="失效时间"><el-date-picker v-model="form.endAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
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
import { shortTime } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const store = useAdminStore()
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.cms.banners(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({
  id: null, title: '', position: 'app_home', imageUrl: '', linkType: 0, linkValue: '',
  cityCode: '', sort: 0, startAt: '', endAt: '', status: 0
})

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, title: row.title, position: row.position || '', imageUrl: row.imageUrl || '',
      linkType: Number(row.linkType || 0), linkValue: row.linkValue || '', cityCode: row.cityCode || '',
      sort: Number(row.sort || 0), startAt: row.startAt || '', endAt: row.endAt || '', status: Number(row.status ?? 0)
    })
  } else {
    Object.assign(form, {
      id: null, title: '', position: 'app_home', imageUrl: '', linkType: 0, linkValue: '',
      cityCode: '', sort: 0, startAt: '', endAt: '', status: 0
    })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.title || !form.imageUrl) {
    ElMessage.warning('请填写标题和图片地址')
    return
  }
  saving.value = true
  try {
    const body: any = {
      title: form.title, position: form.position, imageUrl: form.imageUrl, linkType: Number(form.linkType),
      linkValue: form.linkValue || '', cityCode: form.cityCode || '', sort: Number(form.sort || 0),
      startAt: form.startAt || null, endAt: form.endAt || null, status: Number(form.status)
    }
    if (form.id) await adminApi.cms.updateBanner(form.id, body)
    else await adminApi.cms.createBanner(body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = Number(row.status) === 0 ? 1 : 0
  await adminApi.cms.bannerStatus(row.id, { status: next })
  ElMessage.success('操作成功')
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除 Banner「${row.title}」吗？`, '提示', { type: 'warning' })
  await adminApi.cms.deleteBanner(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
