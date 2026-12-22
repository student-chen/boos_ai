<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>个人中心</template>
      <el-tabs v-model="tab">
        <el-tab-pane label="基本信息" name="basic">
          <el-form label-width="90px" style="max-width: 520px">
            <el-form-item label="手机号"><el-input :model-value="store.me?.phone || ''" disabled /></el-form-item>
            <el-form-item label="用户编号"><el-input :model-value="store.me?.userNo || ''" disabled /></el-form-item>
            <el-form-item label="昵称"><el-input v-model="meForm.nickname" maxlength="64" /></el-form-item>
            <el-form-item label="头像">
              <div class="avatar-box">
                <el-avatar :size="64" :src="meForm.avatar || undefined">{{ (meForm.nickname || '游')[0] }}</el-avatar>
                <input ref="avatarInput" type="file" accept=".jpg,.jpeg,.png,.webp" style="display: none" @change="onAvatarFile" />
                <el-button size="small" :loading="avatarUploading" @click="avatarInput?.click()">上传头像</el-button>
                <span class="muted">支持 jpg / png / webp，单个不超过 2MB</span>
              </div>
            </el-form-item>
            <el-form-item label="头像地址"><el-input v-model="meForm.avatar" maxlength="500" /></el-form-item>
            <el-form-item label="性别">
              <el-select v-model="meForm.gender" style="width: 160px">
                <el-option :value="0" label="保密" />
                <el-option :value="1" label="男" />
                <el-option :value="2" label="女" />
              </el-select>
            </el-form-item>
            <el-form-item label="出生年份"><el-input-number v-model="meForm.birthYear" :min="1940" :max="2015" /></el-form-item>
            <el-button type="primary" :loading="saving" @click="saveMe">保存基本信息</el-button>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="求职资料" name="profile">
          <el-form label-width="90px" style="max-width: 560px">
            <el-form-item label="当前城市"><el-input v-model="profileForm.currentCityCode" maxlength="12" placeholder="城市编码，如 110100" /></el-form-item>
            <el-form-item label="工作年限"><el-input v-model="profileForm.workYearsCode" maxlength="8" placeholder="编码，如 0/1/2/3..." /></el-form-item>
            <el-form-item label="最高学历"><el-input v-model="profileForm.highestDegreeCode" maxlength="8" placeholder="编码，如 0-6" /></el-form-item>
            <el-form-item label="求职状态">
              <el-select v-model="profileForm.jobStatus" style="width: 200px">
                <el-option :value="0" label="离职-随时到岗" />
                <el-option :value="1" label="在职-月内到岗" />
                <el-option :value="2" label="在职-考虑机会" />
                <el-option :value="3" label="在职-暂不考虑" />
              </el-select>
            </el-form-item>
            <el-form-item label="自我介绍"><el-input v-model="profileForm.selfIntro" type="textarea" :rows="3" maxlength="1000" show-word-limit /></el-form-item>
            <el-form-item label="个人优势"><el-input v-model="profileForm.advantage" type="textarea" :rows="3" maxlength="1000" show-word-limit /></el-form-item>
            <el-button type="primary" :loading="saving" @click="saveProfile">保存求职资料</el-button>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="隐私与通知" name="setting">
          <el-form label-width="140px" style="max-width: 560px">
            <el-form-item label="隐藏活跃状态"><el-switch v-model="settingForm.hideOnline" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="简历可见"><el-switch v-model="settingForm.resumeVisibility" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="站内消息通知"><el-switch v-model="settingForm.notifyIm" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="App 推送"><el-switch v-model="settingForm.notifyPush" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="短信通知"><el-switch v-model="settingForm.notifySms" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="营销消息"><el-switch v-model="settingForm.notifyMarketing" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-button type="primary" :loading="saving" @click="saveSetting">保存设置</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { userApi, fileApi } from '@/api'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const tab = ref('basic')
const loading = ref(false)
const saving = ref(false)
const avatarInput = ref<HTMLInputElement | null>(null)
const avatarUploading = ref(false)

const meForm = reactive<any>({ nickname: '', avatar: '', gender: 0, birthYear: undefined })
const profileForm = reactive<any>({ currentCityCode: '', workYearsCode: '', highestDegreeCode: '', jobStatus: 0, selfIntro: '', advantage: '' })
const settingForm = reactive<any>({ hideOnline: 0, resumeVisibility: 1, notifyIm: 1, notifyPush: 1, notifySms: 1, notifyMarketing: 0 })

function fill() {
  const me = store.me
  if (!me) return
  Object.assign(meForm, { nickname: me.nickname || '', avatar: me.avatar || '', gender: me.gender ?? 0, birthYear: me.birthYear ?? undefined })
  Object.assign(profileForm, me.profile || {})
  Object.assign(settingForm, me.setting || {})
}

async function reload() {
  loading.value = true
  try {
    await store.fetchMe()
    fill()
  } finally {
    loading.value = false
  }
}

async function onAvatarFile(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (['jpg', 'jpeg', 'png', 'webp'].indexOf(ext) < 0) {
    ElMessage.warning('头像仅支持 jpg / png / webp 格式')
    return
  }
  if (file.size <= 0 || file.size > 2 * 1024 * 1024) {
    ElMessage.warning('头像大小需在 2MB 以内')
    return
  }
  avatarUploading.value = true
  try {
    const res = await fileApi.upload(file, 'avatar')
    meForm.avatar = res.url || ''
    ElMessage.success('头像已上传，点击「保存基本信息」后生效')
  } catch {
    /* 已 toast */
  } finally {
    avatarUploading.value = false
  }
}

async function saveMe() {
  saving.value = true
  try {
    const payload: any = {}
    if (meForm.nickname) payload.nickname = meForm.nickname
    if (meForm.avatar !== null) payload.avatar = meForm.avatar
    payload.gender = meForm.gender
    if (meForm.birthYear) payload.birthYear = meForm.birthYear
    store.me = await userApi.updateMe(payload)
    fill()
    ElMessage.success('已保存')
  } catch {
    /* ignore */
  } finally {
    saving.value = false
  }
}

async function saveProfile() {
  saving.value = true
  try {
    await userApi.updateProfile({ ...profileForm })
    await reload()
    ElMessage.success('已保存')
  } catch {
    /* ignore */
  } finally {
    saving.value = false
  }
}

async function saveSetting() {
  saving.value = true
  try {
    const { blockedCompanyIds, ...rest } = settingForm
    await userApi.updateSetting({ ...rest })
    await reload()
    ElMessage.success('已保存')
  } catch {
    /* ignore */
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  fill()
  if (!store.me) reload()
})
</script>

<style scoped>
.avatar-box { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.muted { color: #8fa2a3; font-size: 12px; }
</style>
