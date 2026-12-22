<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <div class="head">
        <div>
          <h2 style="margin: 0">附件简历</h2>
          <div class="muted" style="margin-top: 6px">支持 PDF / Word（pdf、doc、docx），最多 5 个附件，单个不超过 20MB</div>
        </div>
        <div class="head-actions">
          <el-button size="small" @click="$router.push('/resume')">返回我的简历</el-button>
          <input ref="fileInput" type="file" accept=".pdf,.doc,.docx" style="display: none" @change="onFileChange" />
          <el-button size="small" type="primary" :loading="uploading" @click="pickFile">添加附件</el-button>
        </div>
      </div>

      <el-divider />

      <el-empty v-if="!loading && attachments.length === 0" description="暂无附件简历，点击右上角添加" />

      <div v-for="a in attachments" :key="a.id" class="att-row">
        <div class="att-main">
          <div class="att-title-row">
            <span class="att-icon">{{ fileExtText(a.fileType) }}</span>
            <b class="att-name">{{ a.fileName }}</b>
            <el-tag v-if="a.isDefault === 1" size="small" type="success">默认附件</el-tag>
            <el-tag size="small" :type="a.parseStatus === 1 ? 'success' : a.parseStatus === 2 ? 'danger' : 'warning'" effect="plain">
              {{ parseText(a.parseStatus) }}
            </el-tag>
          </div>
          <div class="muted" style="margin-top: 6px">
            大小 {{ sizeText(a.fileSize) }} · 上传于 {{ shortTime(a.createdAt) }}
          </div>
        </div>
        <div class="att-actions">
          <el-button size="small" :disabled="a.isDefault === 1" @click="onDefault(a)">设为默认</el-button>
          <el-button size="small" :loading="a.__reparsing" @click="onReparse(a)">重新解析</el-button>
          <el-button size="small" type="danger" plain @click="onDelete(a)">删除</el-button>
        </div>
      </div>

      <div class="tip-box">
        <div class="tip-title">说明</div>
        <div class="muted">附件将上传至平台文件服务保存，招聘者在获得授权后即可在线预览或下载；请确保文件内容真实有效。</div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { resumeApi, fileApi } from '@/api'

const loading = ref(false)
const uploading = ref(false)
const attachments = ref<any[]>([])
const fileInput = ref<HTMLInputElement | null>(null)

const extSet = ['pdf', 'doc', 'docx']

function fileExtText(t?: string) {
  return (t || 'file').toUpperCase()
}
function parseText(s?: number) {
  if (s === 1) return '已解析'
  if (s === 2) return '解析失败'
  return '解析中'
}
function sizeText(n?: number) {
  const v = Number(n || 0)
  if (v >= 1024 * 1024) return (v / 1024 / 1024).toFixed(2) + ' MB'
  if (v >= 1024) return (v / 1024).toFixed(1) + ' KB'
  return v + ' B'
}
function shortTime(s?: string) {
  return s ? String(s).replace('T', ' ').slice(0, 16) : '-'
}

const attachmentCount = computed(() => attachments.value.length)

async function load() {
  loading.value = true
  try {
    const res = await resumeApi.getMyResume()
    attachments.value = ((res && res.attachments) || []).map((a: any) => ({ ...a }))
  } catch {
    attachments.value = []
  } finally {
    loading.value = false
  }
}

function pickFile() {
  if (uploading.value) return
  if (attachmentCount.value >= 5) {
    ElMessage.warning('最多上传 5 个附件')
    return
  }
  fileInput.value?.click()
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (attachmentCount.value >= 5) {
    ElMessage.warning('最多上传 5 个附件')
    return
  }
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (extSet.indexOf(ext) < 0) {
    ElMessage.warning('仅支持 pdf/doc/docx 格式的简历附件')
    return
  }
  if (file.size <= 0) {
    ElMessage.warning('文件内容不能为空')
    return
  }
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('附件大小需在 20MB 以内')
    return
  }
  uploading.value = true
  try {
    const up = await fileApi.upload(file, 'resume_attachment')
    await resumeApi.addAttachment({
      fileId: up.fileId,
      fileName: up.fileName || file.name,
      objectKey: up.objectKey,
      fileType: up.fileType || ext,
      fileSize: Number(up.size) || file.size
    })
    ElMessage.success('附件已上传')
    await load()
  } catch {
    /* 已 toast */
  } finally {
    uploading.value = false
  }
}

async function onDefault(a: any) {
  try {
    await resumeApi.defaultAttachment(String(a.id))
    ElMessage.success('已设为默认附件')
    await load()
  } catch {
    /* 已 toast */
  }
}
async function onReparse(a: any) {
  a.__reparsing = true
  try {
    await resumeApi.reparseAttachment(String(a.id))
    ElMessage.success('已重新解析')
    await load()
  } catch {
    /* 已 toast */
  } finally {
    a.__reparsing = false
  }
}
async function onDelete(a: any) {
  try {
    await ElMessageBox.confirm(`确认删除附件「${a.fileName}」？`, '删除附件', { type: 'warning' })
  } catch {
    return
  }
  try {
    await resumeApi.deleteAttachment(String(a.id))
    ElMessage.success('附件已删除')
    await load()
  } catch {
    /* 已 toast */
  }
}

onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.head-actions { display: flex; gap: 8px; }
.att-row { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 14px 4px; border-bottom: 1px solid #edf4f4; flex-wrap: wrap; }
.att-main { flex: 1; min-width: 220px; }
.att-title-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.att-icon { background: #e8f8f7; color: #0aa59c; font-size: 11px; font-weight: 700; padding: 2px 8px; border-radius: 4px; }
.att-name { font-size: 15px; }
.att-actions { display: flex; gap: 8px; }
.tip-box { margin-top: 20px; background: #f0f8f8; border-radius: 8px; padding: 12px 16px; }
.tip-title { font-weight: 600; margin-bottom: 6px; font-size: 14px; }
.muted { color: #8fa2a3; font-size: 13px; }
</style>
