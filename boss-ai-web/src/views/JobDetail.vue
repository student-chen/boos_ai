<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template v-if="job">
        <div class="head">
          <div>
            <div class="title-row">
              <h2 style="margin: 0">{{ job.title }}</h2>
              <span class="salary">{{ salaryText(job) }}</span>
            </div>
            <div class="meta">
              <span>{{ cityText(job.cityCode) }}{{ job.districtCode ? '·' + job.districtCode : '' }}</span>
              <span>{{ job.businessArea }}</span>
              <span>{{ expText(job.experienceCode) }}</span>
              <span>{{ degreeText(job.degreeCode) }}</span>
              <span>{{ jobTypeText(job.jobType) }}</span>
              <span>招 {{ job.headcount }} 人</span>
            </div>
          </div>
          <div class="actions">
            <el-button :type="job.favorite ? 'warning' : 'default'" plain @click="toggleFavorite">
              {{ job.favorite ? '已收藏' : '收藏职位' }}
            </el-button>
            <el-button type="primary" plain @click="openApply">立即投递</el-button>
            <el-button type="primary" @click="openChat">立即沟通</el-button>
          </div>
        </div>

        <div class="section">
          <div class="label">职位福利</div>
          <div class="tags">
            <el-tag v-for="b in job.benefits || []" :key="b" effect="plain">{{ b }}</el-tag>
            <span v-if="!job.benefits?.length" class="muted">暂无</span>
          </div>
        </div>

        <div class="section">
          <div class="label">职位描述</div>
          <div class="desc">{{ job.description }}</div>
        </div>

        <div class="section">
          <div class="label">工作地址</div>
          <div>{{ cityText(job.cityCode) }} {{ job.address || '详见沟通' }}</div>
        </div>

        <div class="section">
          <div class="label">职位数据</div>
          <div class="muted">浏览 {{ job.viewCount }} · 收藏 {{ job.favoriteCount }} · 投递 {{ job.applyCount }} · 沟通 {{ job.chatCount }}</div>
        </div>

        <el-divider />

        <div class="section" v-if="job.company">
          <div class="label" style="display: flex; justify-content: space-between; align-items: center">
            <span>公司信息</span>
            <el-button link type="primary" @click="$router.push(`/companies/${job.companyId}`)">查看企业主页 ›</el-button>
          </div>
          <div class="company">
            <div class="company-name">{{ job.company.name }}</div>
            <div class="muted">{{ job.company.shortName }} · {{ job.company.address || '地址未填写' }}</div>
            <div class="muted" style="margin-top: 6px">{{ job.company.intro || '暂无公司简介' }}</div>
            <div class="tags" style="margin-top: 8px">
              <el-tag v-for="b in job.company.benefits || []" :key="b" size="small" type="info">{{ b }}</el-tag>
            </div>
          </div>
        </div>

        <div class="section" v-if="job.recruiter">
          <div class="label">招聘者</div>
          <div>{{ job.recruiter.name }} <span class="muted">{{ job.recruiter.positionTitle || '' }}</span></div>
        </div>
      </template>
    </el-card>

    <el-dialog v-model="applyDlg.visible" title="投递简历" width="480px">
      <el-form label-width="80px">
        <el-form-item label="职位">{{ job?.title }} · {{ job?.company?.name }}</el-form-item>
        <el-form-item label="打招呼语">
          <el-input v-model="applyDlg.greeting" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="选填：向招聘者介绍一下自己的优势" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="applyDlg.loading" @click="submitApply">确认投递</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="chatDlg.visible" title="立即沟通" width="480px">
      <el-form label-width="80px">
        <el-form-item label="职位">{{ job?.title }} · {{ job?.company?.name }}</el-form-item>
        <el-form-item label="打招呼语">
          <el-input v-model="chatDlg.greeting" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="选填：不填将发送默认打招呼语" />
        </el-form-item>
        <div class="muted" style="padding-left: 80px; font-size: 12px">沟通会在“消息”中建立会话，可直接与招聘者在线聊天。</div>
      </el-form>
      <template #footer>
        <el-button @click="chatDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="chatDlg.loading" @click="submitChat">发起沟通</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { applicationApi, imApi, jobApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { cityName, degreeText, expText, jobTypeText, salaryText } from '@/utils/job'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const job = ref<any>(null)
const loading = ref(false)
const id = String(route.params.id)

function cityText(code: string) {
  return cityName(code)
}

async function load() {
  loading.value = true
  try {
    job.value = await jobApi.detail(id)
  } catch {
    job.value = null
  } finally {
    loading.value = false
  }
}

async function toggleFavorite() {
  if (!store.isLogin) {
    ElMessage.warning('请先登录后再收藏')
    await router.push({path: '/login', query: {redirect: route.fullPath}})
    return
  }
  try {
    if (job.value.favorite) {
      await jobApi.unfavorite(id)
      job.value.favorite = false
      job.value.favoriteCount = Math.max(0, (job.value.favoriteCount || 1) - 1)
      ElMessage.success('已取消收藏')
    } else {
      await jobApi.favorite(id)
      job.value.favorite = true
      job.value.favoriteCount = (job.value.favoriteCount || 0) + 1
      ElMessage.success('收藏成功')
    }
  } catch {
    /* 已 toast */
  }
}

const applyDlg = reactive<any>({ visible: false, greeting: '', loading: false })
function openApply() {
  if (!store.isLogin) {
    ElMessage.warning('请先登录后再投递')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  applyDlg.greeting = ''
  applyDlg.visible = true
}
async function submitApply() {
  applyDlg.loading = true
  try {
    const r = await applicationApi.apply({ jobId: id, greeting: applyDlg.greeting })
    ElMessage.success(r.reapplied ? '已重新投递' : '投递成功，可在“我的求职”中查看进展')
    applyDlg.visible = false
    await load()
  } catch {
    /* 已 toast */
  } finally {
    applyDlg.loading = false
  }
}

const chatDlg = reactive<any>({ visible: false, greeting: '', loading: false })
function openChat() {
  if (!store.isLogin) {
    ElMessage.warning('请先登录后再沟通')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  chatDlg.greeting = ''
  chatDlg.visible = true
}
async function submitChat() {
  chatDlg.loading = true
  try {
    const clientMsgId = 'web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8)
    const r = await imApi.createConversation({ jobId: id, greeting: chatDlg.greeting.trim() || undefined, clientMsgId })
    chatDlg.visible = false
    ElMessage.success(r?.created === false ? '已存在会话，进入沟通' : '会话已建立，开始沟通吧')
    const target = store.isRecruiter && r?.conversation?.role === 'recruiter' ? '/recruiter/messages' : '/me/messages'
    await router.push({ path: target, query: { convId: String(r.convId) } })
  } catch {
    /* 已 toast */
  } finally {
    chatDlg.loading = false
  }
}

onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; }
.head h2 { color: #143336; font-size: 24px; font-weight: 800; }
.title-row { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }
.salary { color: #e88012; font-size: 22px; font-weight: 800; }
.meta { margin-top: 12px; color: #5f7375; display: flex; gap: 8px 16px; flex-wrap: wrap; font-size: 13px; }
.actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.section { margin-top: 24px; }
.label { display: flex; align-items: center; gap: 8px; font-weight: 700; color: #143336; margin-bottom: 10px; }
.label::before { content: ''; width: 4px; height: 15px; border-radius: 4px; background: linear-gradient(180deg, #35d6c9 0%, #0aa59c 100%); }
.tags { display: flex; gap: 8px; flex-wrap: wrap; }
.desc { white-space: pre-wrap; line-height: 1.85; color: #314d4f; font-size: 14px; }
.muted { color: #8fa2a3; font-size: 13px; }
.company { padding: 16px 18px; border-radius: 14px; border: 1px solid #e9f3f3; background: #f6fbfb; }
.company-name { font-size: 16px; font-weight: 700; color: #143336; margin-bottom: 6px; }
</style>
