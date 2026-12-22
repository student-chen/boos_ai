<template>
  <div class="page-card">
    <el-card v-loading="loading" style="margin-bottom: 16px">
      <template #header>
        <div class="head-row">
          <span>招聘者账号设置</span>
          <el-button @click="$router.push('/me/settings')">隐私 / 实名 / 注销</el-button>
        </div>
      </template>

      <el-alert v-if="!store.isRecruiter" type="warning" show-icon :closable="false" style="margin-bottom: 14px"
        title="当前账号尚未开通招聘者身份，完善资料并保存后将开通招聘者身份（需重新登录生效）" />

      <el-divider content-position="left">招聘者名片</el-divider>
      <el-form :model="profile" label-width="110px" style="max-width: 620px">
        <el-form-item label="真实姓名" required>
          <el-input v-model="profile.realName" maxlength="32" placeholder="2-32 位中文或字母" />
        </el-form-item>
        <el-form-item label="职位头衔" required>
          <el-input v-model="profile.positionTitle" maxlength="64" placeholder="如：招聘经理 / 技术负责人" />
        </el-form-item>
        <el-form-item label="工作邮箱">
          <el-input v-model="profile.workEmail" maxlength="128" placeholder="用于接收面试与候选人提醒（选填）" />
        </el-form-item>
        <el-form-item label="所属企业">
          <span v-if="store.me?.company">{{ store.me.company.name }}（{{ verifyStatusText(store.me.company.verifyStatus) }}）</span>
          <span v-else class="muted">尚未绑定企业</span>
          <el-button link type="primary" style="margin-left: 12px" @click="$router.push('/recruiter/company')">企业主页管理</el-button>
          <el-button link type="primary" @click="$router.push('/recruiter/onboarding')">入驻认证</el-button>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="saveProfile">保存招聘者资料</el-button>
          <el-button @click="fillFromMe">重置</el-button>
        </el-form-item>
      </el-form>

      <el-divider content-position="left">通知偏好</el-divider>
      <el-form label-width="130px" style="max-width: 620px">
        <el-form-item label="站内消息通知">
          <el-switch v-model="setting.notifyIm" :active-value="1" :inactive-value="0" />
          <span class="hint">候选人沟通、面试相关站内提醒</span>
        </el-form-item>
        <el-form-item label="App 推送通知">
          <el-switch v-model="setting.notifyPush" :active-value="1" :inactive-value="0" />
          <span class="hint">通过推送通道发送到设备</span>
        </el-form-item>
        <el-form-item label="短信通知">
          <el-switch v-model="setting.notifySms" :active-value="1" :inactive-value="0" />
          <span class="hint">重要事项通过短信提醒</span>
        </el-form-item>
        <el-form-item label="营销与活动通知">
          <el-switch v-model="setting.notifyMarketing" :active-value="1" :inactive-value="0" />
          <span class="hint">活动优惠、功能上新等</span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingSetting" @click="saveSetting">保存通知偏好</el-button>
        </el-form-item>
      </el-form>

      <el-divider content-position="left">账号与安全</el-divider>
      <el-form label-width="130px" style="max-width: 620px">
        <el-form-item label="登录手机号">{{ store.me?.phone || '-' }}</el-form-item>
        <el-form-item label="登录密码">
          <el-button size="small" @click="openPwd">修改密码</el-button>
        </el-form-item>
        <el-form-item label="实名认证">
          <template v-if="store.me?.realNameStatus === 1">
            <el-tag type="success" size="small">已实名认证</el-tag>
          </template>
          <template v-else>
            <el-tag type="info" size="small">未实名</el-tag>
            <el-button size="small" type="primary" link style="margin-left: 8px" @click="$router.push('/me/settings')">前往实名</el-button>
          </template>
        </el-form-item>
      </el-form>
    </el-card>

    <el-dialog v-model="pwdDlg.visible" title="修改密码" width="440px">
      <el-form label-width="90px">
        <el-form-item label="原密码">
          <el-input v-model="pwdDlg.oldPassword" type="password" show-password maxlength="32" placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdDlg.newPassword" type="password" show-password maxlength="32" placeholder="8-20 位，需含字母和数字" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="pwdDlg.confirm" type="password" show-password maxlength="32" placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="pwdDlg.loading" @click="submitPwd">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi, userApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { verifyStatusText } from '@/utils/company'

const store = useUserStore()
const loading = ref(false)
const saving = ref(false)
const savingSetting = ref(false)

const profile = reactive<any>({ realName: '', positionTitle: '', workEmail: '' })
const setting = reactive<any>({ notifyIm: 1, notifyPush: 1, notifySms: 1, notifyMarketing: 0 })

function fillFromMe() {
  const r = store.me?.recruiter || {}
  Object.assign(profile, {
    realName: r.realName || '',
    positionTitle: r.positionTitle || '',
    workEmail: r.workEmail || ''
  })
}

async function load() {
  loading.value = true
  try {
    if (!store.me) await store.fetchMe().catch(() => {})
    fillFromMe()
    try {
      const s = await userApi.getSetting()
      Object.assign(setting, {
        notifyIm: s?.notifyIm ?? 1,
        notifyPush: s?.notifyPush ?? 1,
        notifySms: s?.notifySms ?? 1,
        notifyMarketing: s?.notifyMarketing ?? 0
      })
    } catch {
      /* 设置加载失败不阻塞资料编辑 */
    }
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  const realName = String(profile.realName || '').trim()
  const positionTitle = String(profile.positionTitle || '').trim()
  const workEmail = String(profile.workEmail || '').trim()
  if (!/^[\u4e00-\u9fa5A-Za-z·]{2,32}$/.test(realName)) {
    ElMessage.warning('请填写 2-32 位真实姓名（中文或字母）')
    return
  }
  if (!positionTitle) {
    ElMessage.warning('请填写职位头衔')
    return
  }
  if (workEmail && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(workEmail)) {
    ElMessage.warning('工作邮箱格式不正确')
    return
  }
  saving.value = true
  try {
    await userApi.updateRecruiterProfile({ realName, positionTitle, workEmail: workEmail || undefined })
    await store.fetchMe().catch(() => {})
    fillFromMe()
    ElMessage.success(store.isRecruiter ? '招聘者资料已保存' : '资料已保存，请退出后重新登录以开通招聘者身份')
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

async function saveSetting() {
  savingSetting.value = true
  try {
    const res = await userApi.updateSetting({
      hideOnline: store.me?.setting?.hideOnline ?? 0,
      resumeVisibility: store.me?.setting?.resumeVisibility ?? 1,
      notifyIm: setting.notifyIm,
      notifyPush: setting.notifyPush,
      notifySms: setting.notifySms,
      notifyMarketing: setting.notifyMarketing,
      blockedCompanyIds: store.me?.setting?.blockedCompanyIds || []
    })
    if (store.me) store.me.setting = res
    ElMessage.success('通知偏好已保存')
  } catch {
    /* 已 toast */
  } finally {
    savingSetting.value = false
  }
}

const pwdDlg = reactive<any>({ visible: false, loading: false, oldPassword: '', newPassword: '', confirm: '' })
function openPwd() {
  Object.assign(pwdDlg, { visible: true, loading: false, oldPassword: '', newPassword: '', confirm: '' })
}
async function submitPwd() {
  if (!pwdDlg.oldPassword) {
    ElMessage.warning('请输入原密码')
    return
  }
  const np = String(pwdDlg.newPassword || '')
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,20}$/.test(np)) {
    ElMessage.warning('新密码需为 8-20 位，且同时包含字母和数字')
    return
  }
  if (np !== pwdDlg.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdDlg.loading = true
  try {
    await authApi.changePassword({ oldPassword: pwdDlg.oldPassword, newPassword: np })
    pwdDlg.visible = false
    ElMessage.success('密码修改成功')
  } catch {
    /* 已 toast */
  } finally {
    pwdDlg.loading = false
  }
}

onMounted(load)
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.hint { color: #8fa2a3; font-size: 12px; margin-left: 10px; }
.muted { color: #8fa2a3; font-size: 12px; }
</style>
