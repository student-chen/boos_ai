<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>
        <div class="head-row">
          <span>{{ isEdit ? '编辑职位' : '发布职位' }}</span>
          <div>
            <el-button @click="$router.push('/recruiter/jobs')">返回职位管理</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="isEdit && jobStatus === 1" type="warning" show-icon :closable="false" style="margin-bottom: 14px"
        title="职位正在审核中，修改内容不会改变审核状态" />
      <el-alert v-if="isEdit && jobStatus === 5" type="info" show-icon :closable="false" style="margin-bottom: 14px"
        title="已关闭的职位不可编辑" />
      <el-alert v-if="isEdit && jobStatus === 2" type="success" show-icon :closable="false" style="margin-bottom: 14px"
        title="职位招聘中，修改保存后立即生效" />
      <el-alert v-if="isEdit && jobStatus === 3 && detail.auditRemark" type="error" show-icon :closable="false" style="margin-bottom: 14px"
        :title="`审核驳回原因：${detail.auditRemark}`" />

      <el-form :model="form" label-width="110px" class="form-box">
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="职位名称" required>
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="如：高级 Java 开发工程师" :disabled="readonly" />
        </el-form-item>
        <el-form-item label="职位分类" required>
          <el-select v-model="form.categoryId" filterable placeholder="请选择二级职位分类" style="width: 100%" :disabled="readonly">
            <el-option-group v-for="g in categories" :key="g.id" :label="g.name">
              <el-option v-for="c in g.children || []" :key="c.id" :label="c.name" :value="c.id" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="薪资范围" required>
          <div style="display: flex; gap: 8px; align-items: center; flex-wrap: wrap">
            <el-input-number v-model="form.salaryMin" :min="1000" :max="1000000" :step="1000" controls-position="right" :disabled="readonly" />
            <span>-</span>
            <el-input-number v-model="form.salaryMax" :min="1000" :max="1000000" :step="1000" controls-position="right" :disabled="readonly" />
            <el-select v-model="form.salaryMonths" style="width: 100px" :disabled="readonly">
              <el-option v-for="m in [12, 13, 14, 15, 16, 18, 20, 24]" :key="m" :label="m + '薪'" :value="m" />
            </el-select>
            <span class="muted">元/月</span>
          </div>
        </el-form-item>
        <el-form-item label="经验/学历/类型">
          <div style="display: flex; gap: 8px; width: 100%; flex-wrap: wrap">
            <el-select v-model="form.experienceCode" style="width: 130px" :disabled="readonly">
              <el-option v-for="(t, k) in expOptions" :key="k" :label="t" :value="k" />
            </el-select>
            <el-select v-model="form.degreeCode" style="width: 130px" :disabled="readonly">
              <el-option v-for="(t, k) in degreeOptions" :key="k" :label="t" :value="k" />
            </el-select>
            <el-select v-model="form.jobType" style="width: 100px" :disabled="readonly">
              <el-option label="全职" :value="1" />
              <el-option label="兼职" :value="2" />
              <el-option label="实习" :value="3" />
            </el-select>
            <el-input-number v-model="form.headcount" :min="1" :max="999" controls-position="right" style="width: 120px" :disabled="readonly" />
            <span class="muted" style="line-height: 32px">人</span>
          </div>
        </el-form-item>
        <el-form-item label="福利标签">
          <el-select v-model="form.benefits" multiple filterable allow-create default-first-option placeholder="选择或输入后回车" style="width: 100%" :disabled="readonly">
            <el-option v-for="b in BENEFIT_OPTIONS" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>

        <el-divider content-position="left">工作地点</el-divider>
        <el-form-item label="工作城市" required>
          <div style="display: flex; gap: 8px; width: 100%">
            <el-select v-model="form.cityCode" placeholder="城市" style="width: 160px" :disabled="readonly">
              <el-option v-for="c in cities" :key="c.code" :label="c.name" :value="c.code" />
            </el-select>
            <el-input v-model="form.businessArea" placeholder="商圈（选填）" style="width: 180px" :disabled="readonly" />
          </div>
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input v-model="form.address" maxlength="255" placeholder="工作地址（选填）" :disabled="readonly" />
        </el-form-item>

        <el-divider content-position="left">职位描述</el-divider>
        <el-form-item label="职位描述" required>
          <el-input v-model="form.description" type="textarea" :rows="10" maxlength="20000" show-word-limit
            placeholder="岗位职责、任职要求、团队介绍等" :disabled="readonly" />
        </el-form-item>

        <el-form-item v-if="!readonly && canSubmit">
          <el-checkbox v-model="form.submit">{{ isEdit ? '保存并提交审核（重新进入审核流程）' : '保存并提交审核' }}</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button v-if="!readonly" type="primary" :loading="saving" @click="save">保存</el-button>
          <el-button v-if="isEdit && !readonly" :loading="saving" @click="save(false)">仅保存草稿</el-button>
          <el-button @click="$router.push('/recruiter/jobs')">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { jobApi } from '@/api'
import { cities } from '@/utils/job'
import { BENEFIT_OPTIONS } from '@/utils/company'

const route = useRoute()
const router = useRouter()

const expOptions: Record<string, string> = { '0': '经验不限', '1': '在校/应届', '2': '1年以内', '3': '1-3年', '4': '3-5年', '5': '5-10年', '6': '10年以上' }
const degreeOptions: Record<string, string> = { '0': '学历不限', '1': '初中及以下', '2': '中专/中技', '3': '大专', '4': '本科', '5': '硕士', '6': '博士' }

const loading = ref(false)
const saving = ref(false)
const categories = ref<any[]>([])
const detail = ref<any>({})
const jobStatus = ref<number>(0)

const isEdit = computed(() => !!route.params.id)
const readonly = computed(() => isEdit.value && jobStatus.value === 5)
const canSubmit = computed(() => !isEdit.value || [0, 3, 4, 6].includes(jobStatus.value))

const emptyForm = () => ({
  title: '', categoryId: undefined as any, salaryMin: 10000, salaryMax: 20000, salaryMonths: 12,
  cityCode: '310100', businessArea: '', address: '', experienceCode: '0', degreeCode: '0',
  jobType: 1, headcount: 1, benefits: [] as string[], description: '', submit: true
})
const form = reactive<any>(emptyForm())

async function load() {
  if (!route.params.id) {
    Object.assign(form, emptyForm())
    detail.value = {}
    jobStatus.value = 0
    return
  }
  loading.value = true
  try {
    const d = await jobApi.recruiterJobDetail(String(route.params.id))
    detail.value = d || {}
    jobStatus.value = Number(d?.status ?? 0)
    Object.assign(form, {
      title: d.title || '', categoryId: d.categoryId, salaryMin: d.salaryMin, salaryMax: d.salaryMax,
      salaryMonths: d.salaryMonths || 12, cityCode: d.cityCode || '310100', businessArea: d.businessArea || '',
      address: d.address || '', experienceCode: d.experienceCode || '0', degreeCode: d.degreeCode || '0',
      jobType: d.jobType || 1, headcount: d.headcount || 1, benefits: d.benefits || [],
      description: d.description || '', submit: [0, 3, 4, 6].includes(Number(d?.status))
    })
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function save(forceSubmit?: boolean) {
  if (readonly.value) return
  if (!form.title || !form.title.trim()) {
    ElMessage.warning('请填写职位名称')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择职位分类')
    return
  }
  if (!form.cityCode) {
    ElMessage.warning('请选择工作城市')
    return
  }
  if (!form.salaryMin || !form.salaryMax || Number(form.salaryMax) < Number(form.salaryMin)) {
    ElMessage.warning('请正确填写薪资范围（最高薪资不能低于最低薪资）')
    return
  }
  if (!form.description || !form.description.trim()) {
    ElMessage.warning('请填写职位描述')
    return
  }
  const submit = typeof forceSubmit === 'boolean' ? forceSubmit : (canSubmit.value && !!form.submit)
  const payload = {
    title: form.title.trim(),
    categoryId: form.categoryId,
    salaryMin: form.salaryMin,
    salaryMax: form.salaryMax,
    salaryMonths: form.salaryMonths,
    cityCode: form.cityCode,
    businessArea: (form.businessArea || '').trim(),
    address: (form.address || '').trim(),
    experienceCode: form.experienceCode,
    degreeCode: form.degreeCode,
    jobType: form.jobType,
    headcount: form.headcount,
    benefits: form.benefits || [],
    description: form.description,
    submit: !readonly.value && submit
  }
  saving.value = true
  try {
    if (isEdit.value) {
      await jobApi.updateJob(String(route.params.id), payload)
      ElMessage.success(payload.submit ? '已保存并提交审核' : '职位已保存')
    } else {
      await jobApi.createJob(payload)
      ElMessage.success(payload.submit ? '职位已保存并提交审核' : '草稿已保存')
    }
    router.push('/recruiter/jobs')
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  jobApi.categories().then((r) => (categories.value = r || [])).catch(() => {})
  load()
})

watch(() => route.params.id, () => load())
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.form-box { max-width: 860px; }
.muted { color: #8fa2a3; font-size: 12px; }
</style>
