<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template v-if="company">
        <div class="hero">
          <div class="logo">
            <img v-if="company.logo" :src="company.logo" alt="logo" />
            <span v-else>{{ (company.shortName || company.name || '企')[0] }}</span>
          </div>
          <div class="hero-main">
            <div class="name-row">
              <h2 style="margin: 0">{{ company.name }}</h2>
              <el-tag v-if="company.verifyStatus === 2" type="success" size="small">已认证</el-tag>
              <el-tag v-else type="info" size="small">未认证</el-tag>
            </div>
            <div class="meta">
              <span v-if="company.shortName">简称：{{ company.shortName }}</span>
              <span v-if="company.industryCode">行业：{{ company.industryCode }}</span>
              <span v-if="company.scaleCode">规模：{{ company.scaleCode }}</span>
              <span v-if="company.cityCode">城市：{{ cityName(company.cityCode) }}</span>
            </div>
            <div class="meta" v-if="company.address">地址：{{ company.address }}</div>
          </div>
        </div>

        <el-divider />

        <div class="section">
          <div class="label">公司简介</div>
          <div class="intro">{{ company.intro || '暂无公司简介' }}</div>
        </div>

        <div class="section" v-if="(company.benefits || []).length">
          <div class="label">公司福利</div>
          <div class="tags">
            <el-tag v-for="b in company.benefits" :key="b" effect="plain">{{ b }}</el-tag>
          </div>
        </div>

        <div class="section" v-if="(company.photoUrls || []).length">
          <div class="label">公司环境</div>
          <div class="photos">
            <el-image
              v-for="(p, i) in company.photoUrls"
              :key="i"
              :src="p"
              :preview-src-list="company.photoUrls"
              :initial-index="i"
              fit="cover"
              class="photo"
              preview-teleported
            />
          </div>
        </div>
      </template>
      <el-empty v-else-if="!loading" description="企业不存在或已下线" />
    </el-card>

    <el-card style="margin-top: 16px">
      <div class="sec-head">
        <span class="label" style="margin: 0">在招职位（{{ total }}）</span>
      </div>
      <div v-loading="jobLoading">
        <el-empty v-if="!jobLoading && jobs.length === 0" description="该企业暂无在招职位" :image-size="60" />
        <div v-for="job in jobs" :key="job.id" class="job-row" @click="goJob(job.id)">
          <div>
            <div>
              <span class="job-title">{{ job.title }}</span>
              <span class="salary">{{ salaryText(job) }}</span>
            </div>
            <div class="job-meta">
              {{ cityName(job.cityCode) }} · {{ expText(job.experienceCode) }} · {{ degreeText(job.degreeCode) }} · {{ jobTypeText(job.jobType) }}
            </div>
            <div class="tags" v-if="(job.benefits || []).length" style="margin-top: 6px">
              <el-tag v-for="b in (job.benefits || []).slice(0, 5)" :key="b" size="small" type="info">{{ b }}</el-tag>
            </div>
          </div>
          <span class="muted">{{ job.refreshAt ? shortTime(job.refreshAt) : '' }}</span>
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
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { jobApi } from '@/api'
import { cityName, degreeText, expText, jobTypeText, salaryText } from '@/utils/job'

const route = useRoute()
const router = useRouter()
const companyId = String(route.params.id || '')

const loading = ref(false)
const company = ref<any>(null)
const jobLoading = ref(false)
const jobs = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10

function shortTime(s?: string) {
  return s ? String(s).replace('T', ' ').slice(0, 16) : ''
}

async function loadCompany() {
  loading.value = true
  try {
    company.value = await jobApi.companyDetail(companyId)
  } catch {
    company.value = null
  } finally {
    loading.value = false
  }
}

async function loadJobs() {
  jobLoading.value = true
  try {
    const res = await jobApi.companyJobs(companyId, { pageNum: page.value, pageSize })
    jobs.value = (res && res.list) || []
    total.value = Number((res && res.total) || 0)
  } catch {
    jobs.value = []
    total.value = 0
  } finally {
    jobLoading.value = false
  }
}

function onPage(p: number) {
  page.value = p
  loadJobs()
}

function goJob(id: string) {
  router.push(`/job/${id}`)
}

onMounted(() => {
  loadCompany()
  loadJobs()
})
</script>

<style scoped>
.hero { display: flex; gap: 20px; align-items: center; }
.logo { width: 84px; height: 84px; border-radius: 12px; background: #e8f8f7; color: #0aa59c; display: flex; align-items: center; justify-content: center; font-size: 32px; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.logo img { width: 100%; height: 100%; object-fit: cover; }
.hero-main { flex: 1; min-width: 0; }
.name-row { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.meta { color: #5f7375; font-size: 13px; margin-top: 8px; display: flex; gap: 16px; flex-wrap: wrap; }
.section { margin-top: 16px; }
.label { font-weight: 600; margin-bottom: 8px; }
.intro { white-space: pre-wrap; line-height: 1.8; color: #1f2d2f; }
.tags { display: flex; gap: 8px; flex-wrap: wrap; }
.photos { display: flex; gap: 12px; flex-wrap: wrap; }
.photo { width: 160px; height: 110px; border-radius: 8px; overflow: hidden; }
.sec-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.job-row { display: flex; justify-content: space-between; align-items: center; padding: 14px 4px; border-bottom: 1px solid #edf4f4; cursor: pointer; }
.job-title { font-weight: 600; font-size: 15px; }
.salary { color: #f56c6c; font-weight: 600; margin-left: 10px; }
.job-meta { color: #8fa2a3; font-size: 13px; margin-top: 6px; }
.muted { color: #8fa2a3; font-size: 13px; }
</style>
