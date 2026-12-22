<template>
  <div class="page-card">
    <el-card>
      <div class="head">
        <h2 style="margin: 0">意见反馈</h2>
        <el-button size="small" @click="$router.push('/help')">查看帮助中心</el-button>
      </div>

      <el-form label-width="90px" style="margin-top: 16px">
        <el-form-item label="反馈内容" required>
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="5"
            maxlength="1000"
            show-word-limit
            placeholder="请描述你遇到的问题或建议（1-1000 字）"
          />
        </el-form-item>
        <el-form-item label="图片">
          <div style="width: 100%">
            <div class="img-list" v-if="form.images.length">
              <el-tag v-for="(img, i) in form.images" :key="i" closable @close="form.images.splice(i, 1)">{{ img }}</el-tag>
            </div>
            <div class="img-add-row">
              <el-input v-model="imgInput" maxlength="500" placeholder="选填：粘贴图片地址后点击添加，或直接上传图片，最多 6 张" style="flex: 1" @keyup.enter="addImage" />
              <el-button size="small" :disabled="form.images.length >= 6" @click="addImage">添加链接</el-button>
              <input ref="imgFileInput" type="file" accept=".jpg,.jpeg,.png,.webp,.gif" style="display: none" @change="onImageFile" />
              <el-button size="small" type="primary" :loading="imgUploading" :disabled="form.images.length >= 6" @click="pickImage">上传图片</el-button>
            </div>
            <div class="muted" style="margin-top: 6px">支持 jpg / png / webp / gif，单张不超过 10MB</div>
          </div>
        </el-form-item>
        <el-form-item label="联系方式">
          <el-input v-model="form.contact" maxlength="100" placeholder="选填：手机号 / 邮箱 / 微信，方便我们回复你" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">提交反馈</el-button>
          <el-button @click="resetForm">重置</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <div class="list-head">
        <span class="label">我的反馈记录</span>
        <el-button size="small" :loading="loading" @click="load">刷新</el-button>
      </div>
      <div v-loading="loading">
        <el-empty v-if="!loading && list.length === 0" description="暂无反馈记录" :image-size="60" />
        <div v-for="f in list" :key="f.id" class="fb-card">
          <div class="fb-head">
            <span class="muted">{{ f.createdAt || '-' }}</span>
            <el-tag size="small" :type="f.status === 1 ? 'success' : 'warning'">{{ f.statusText || (f.status === 1 ? '已回复' : '待处理') }}</el-tag>
            <el-tag size="small" type="info" effect="plain">{{ f.userRole === 2 ? '招聘者' : '求职者' }}</el-tag>
          </div>
          <div class="fb-content">{{ f.content }}</div>
          <div v-if="(f.images || []).length" class="fb-images">
            <a v-for="(img, i) in f.images" :key="i" :href="img" target="_blank" rel="noopener">{{ img }}</a>
          </div>
          <div v-if="f.contact" class="muted">联系方式：{{ f.contact }}</div>
          <div v-if="f.reply" class="fb-reply">
            <div class="reply-title">官方回复 <span class="muted" v-if="f.repliedAt">{{ f.repliedAt }}</span></div>
            <div class="reply-text">{{ f.reply }}</div>
          </div>
        </div>
        <el-pagination
          v-if="total > 0"
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          style="margin-top: 16px; justify-content: flex-end"
          @current-change="onPage"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { userApi, fileApi } from '@/api'

const form = reactive<{ content: string; images: string[]; contact: string }>({ content: '', images: [], contact: '' })
const imgInput = ref('')
const imgFileInput = ref<HTMLInputElement | null>(null)
const imgUploading = ref(false)
const submitting = ref(false)

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10

function addImage() {
  const v = imgInput.value.trim()
  if (!v) return
  if (form.images.length >= 6) {
    ElMessage.warning('图片最多 6 张')
    return
  }
  if (v.length > 500) {
    ElMessage.warning('图片地址过长')
    return
  }
  if (!form.images.includes(v)) form.images.push(v)
  imgInput.value = ''
}
function pickImage() {
  if (form.images.length >= 6) {
    ElMessage.warning('图片最多 6 张')
    return
  }
  imgFileInput.value?.click()
}
async function onImageFile(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (form.images.length >= 6) {
    ElMessage.warning('图片最多 6 张')
    return
  }
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (['jpg', 'jpeg', 'png', 'webp', 'gif'].indexOf(ext) < 0) {
    ElMessage.warning('仅支持 jpg / png / webp / gif 图片')
    return
  }
  if (file.size <= 0 || file.size > 10 * 1024 * 1024) {
    ElMessage.warning('图片大小需在 10MB 以内')
    return
  }
  imgUploading.value = true
  try {
    const res = await fileApi.upload(file, 'feedback')
    let url = res.url || ''
    if (!url && res.fileId) {
      const info = await fileApi.fileUrl(res.fileId)
      url = info.url || ''
    }
    if (!url) {
      ElMessage.warning('图片上传成功但未能获取访问链接，请稍后重试')
      return
    }
    if (!form.images.includes(url)) form.images.push(url)
    ElMessage.success('图片已上传')
  } catch {
    /* 已 toast */
  } finally {
    imgUploading.value = false
  }
}
function resetForm() {
  form.content = ''
  form.images = []
  form.contact = ''
  imgInput.value = ''
}

async function submit() {
  const content = form.content.trim()
  if (content.length < 1) {
    ElMessage.warning('请填写反馈内容')
    return
  }
  if (content.length > 1000) {
    ElMessage.warning('反馈内容最多 1000 字')
    return
  }
  submitting.value = true
  try {
    await userApi.submitFeedback({ content, images: [...form.images], contact: form.contact.trim() })
    ElMessage.success('反馈已提交，感谢你的建议')
    resetForm()
    page.value = 1
    await load()
  } catch {
    /* 已 toast */
  } finally {
    submitting.value = false
  }
}

async function load() {
  loading.value = true
  try {
    const res = await userApi.myFeedback({ pageNum: page.value, pageSize })
    list.value = (res && res.list) || []
    total.value = Number((res && res.total) || 0)
  } catch {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}
function onPage(p: number) {
  page.value = p
  load()
}
onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
.label { font-weight: 600; font-size: 15px; }
.list-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.img-list { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 8px; }
.img-add-row { display: flex; gap: 8px; }
.fb-card { border: 1px solid #e8f0f0; border-radius: 8px; padding: 12px 16px; margin-bottom: 12px; }
.fb-head { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
.fb-content { white-space: pre-wrap; line-height: 1.7; color: #1f2d2f; }
.fb-images { margin-top: 6px; display: flex; flex-direction: column; gap: 2px; font-size: 12px; color: #0aa59c; word-break: break-all; }
.fb-reply { margin-top: 10px; background: #f0f8f8; border-radius: 8px; padding: 10px 12px; }
.reply-title { font-weight: 600; font-size: 13px; margin-bottom: 4px; }
.reply-text { white-space: pre-wrap; line-height: 1.7; color: #5f7375; font-size: 13px; }
.muted { color: #8fa2a3; font-size: 12px; margin-top: 6px; }
</style>
