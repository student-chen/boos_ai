<template>
  <el-card>
    <div class="filter-bar">
      <el-form inline @submit.prevent="search">
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="标题/摘要" @keyup.enter="search" /></el-form-item>
        <el-form-item label="分类"><el-input v-model="query.category" clearable style="width: 120px" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="o in opt.articleStatus" :key="o.value" :value="o.value" :label="o.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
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
      <el-button v-if="store.hasPerm('cms:article:edit')" type="primary" @click="openEdit(null)">新增文章</el-button>
    </div>
    <el-table height="100%" :data="list" v-loading="loading" border size="small">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
      <el-table-column prop="category" label="分类" width="100" />
      <el-table-column prop="author" label="作者" width="100" />
      <el-table-column label="状态" width="105"><template #default="{ row }"><StatusTag :options="opt.articleStatus" :value="row.status" /></template></el-table-column>
      <el-table-column label="置顶" width="70"><template #default="{ row }"><StatusTag :options="opt.hot" :value="row.isTop" /></template></el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="70" />
      <el-table-column label="发布时间" width="150"><template #default="{ row }">{{ shortTime(row.publishedAt) }}</template></el-table-column>
      <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ shortTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openView(row)">预览</el-button>
          <template v-if="store.hasPerm('cms:article:edit')">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="Number(row.status) !== 1" link type="success" @click="onPublish(row)">发布</el-button>
            <el-button v-if="Number(row.status) === 1" link type="warning" @click="onOffline(row)">下线</el-button>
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

  <el-drawer append-to-body v-model="editVisible" :title="form.id ? '编辑文章' : '新增文章'" size="720px">
    <el-form label-width="80px">
      <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
      <el-form-item label="分类"><el-input v-model="form.category" placeholder="如 guide / news" /></el-form-item>
      <el-form-item label="作者"><el-input v-model="form.author" /></el-form-item>
      <el-form-item label="封面图"><el-input v-model="form.coverUrl" /></el-form-item>
      <el-form-item label="摘要"><el-input v-model="form.summary" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="正文"><el-input v-model="form.content" type="textarea" :rows="10" placeholder="支持 HTML" /></el-form-item>
      <el-form-item label="置顶">
        <el-select v-model="form.isTop" style="width: 120px">
          <el-option v-for="o in opt.hot" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!form.id" label="状态">
        <el-select v-model="form.status" style="width: 140px">
          <el-option v-for="o in opt.articleStatus" :key="o.value" :value="o.value" :label="o.label" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitEdit">确定</el-button>
    </template>
  </el-drawer>

  <el-drawer append-to-body v-model="viewVisible" title="文章预览" size="58%">
    <div v-if="viewData" v-loading="viewLoading">
      <h3 style="margin-top: 0">{{ viewData.title }}</h3>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="分类">{{ viewData.category || '-' }}</el-descriptions-item>
        <el-descriptions-item label="作者">{{ viewData.author || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态"><StatusTag :options="opt.articleStatus" :value="viewData.status" /></el-descriptions-item>
        <el-descriptions-item label="发布时间">{{ viewData.publishedAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="摘要" :span="2">{{ viewData.summary || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="section-title">正文</div>
      <pre class="pre-box">{{ viewData.content || '-' }}</pre>
    </div>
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
const { list, total, loading, query, load, search, reset } = useList<any>((p) => adminApi.cms.articles(p))

const saving = ref(false)
const editVisible = ref(false)
const form = reactive<any>({ id: null, title: '', category: '', author: '', coverUrl: '', summary: '', content: '', isTop: 0, status: 0 })

function openEdit(row: any) {
  if (row) {
    Object.assign(form, {
      id: row.id, title: row.title, category: row.category || '', author: row.author || '', coverUrl: row.coverUrl || '',
      summary: row.summary || '', content: '', isTop: Number(row.isTop || 0), status: Number(row.status || 0)
    })
    adminApi.cms.articleDetail(row.id).then((res: any) => {
      if (res) {
        form.content = res.content || ''
        form.coverUrl = res.coverUrl || form.coverUrl
        form.summary = res.summary || form.summary
      }
    })
  } else {
    Object.assign(form, { id: null, title: '', category: '', author: '', coverUrl: '', summary: '', content: '', isTop: 0, status: 0 })
  }
  editVisible.value = true
}

async function submitEdit() {
  if (!form.title || !form.content) {
    ElMessage.warning('请填写标题和正文')
    return
  }
  saving.value = true
  try {
    const body: any = {
      title: form.title, category: form.category || '', coverUrl: form.coverUrl || '', summary: form.summary || '',
      content: form.content, author: form.author || '', isTop: Number(form.isTop)
    }
    if (form.id) {
      await adminApi.cms.updateArticle(form.id, body)
    } else {
      body.status = Number(form.status)
      await adminApi.cms.createArticle(body)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onPublish(row: any) {
  await adminApi.cms.publishArticle(row.id)
  ElMessage.success('已发布')
  load()
}
async function onOffline(row: any) {
  await adminApi.cms.offlineArticle(row.id)
  ElMessage.success('已下线')
  load()
}
async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定删除文章「${row.title}」吗？`, '提示', { type: 'warning' })
  await adminApi.cms.deleteArticle(row.id)
  ElMessage.success('已删除')
  load()
}

const viewVisible = ref(false)
const viewLoading = ref(false)
const viewData = ref<any>(null)
async function openView(row: any) {
  viewVisible.value = true
  viewLoading.value = true
  viewData.value = row
  try {
    viewData.value = await adminApi.cms.articleDetail(row.id)
  } finally {
    viewLoading.value = false
  }
}
</script>
