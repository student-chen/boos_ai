<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <h2 style="margin: 0 0 8px">账号设置</h2>
      <div class="muted">管理隐私、通知偏好与账号安全</div>

      <el-divider />

      <div class="section">
        <div class="label">隐私设置</div>
        <el-form label-width="130px" style="max-width: 560px">
          <el-form-item label="隐藏活跃状态">
            <el-switch v-model="form.hideOnline" :active-value="1" :inactive-value="0" />
            <span class="hint">开启后企业端不显示你的“近期活跃”标识</span>
          </el-form-item>
          <el-form-item label="简历对招聘者可见">
            <el-switch v-model="form.resumeVisibility" :active-value="1" :inactive-value="0" />
            <span class="hint">关闭后招聘者无法搜索到你的在线简历</span>
          </el-form-item>
          <el-form-item label="屏蔽企业">
            <div style="width: 100%">
              <div class="blocked-list" v-if="blockedList.length">
                <el-tag v-for="c in blockedList" :key="c.id" closable @close="removeBlocked(c.id)">{{ c.name }}</el-tag>
              </div>
              <div v-else class="muted">暂未屏蔽任何企业</div>
              <div class="search-row">
                <el-input
                  v-model="companyKeyword"
                  placeholder="输入企业名称搜索并添加屏蔽"
                  clearable
                  style="flex: 1"
                  @keyup.enter="searchCompany"
                  @clear="searchResults = []"
                />
                <el-button :loading="searching" @click="searchCompany">搜索企业</el-button>
              </div>
              <div v-if="searchResults.length" class="search-results">
                <div v-for="c in searchResults" :key="c.id" class="search-item">
                  <span>{{ c.name }}</span>
                  <el-button link type="primary" size="small" :disabled="blockedIds.includes(String(c.id))" @click="addBlocked(c)">
                    {{ blockedIds.includes(String(c.id)) ? '已屏蔽' : '屏蔽' }}
                  </el-button>
                </div>
              </div>
            </div>
          </el-form-item>
        </el-form>
      </div>

      <el-divider />

      <div class="section">
        <div class="label">通知偏好</div>
        <el-form label-width="130px" style="max-width: 560px">
          <el-form-item label="站内消息通知">
            <el-switch v-model="form.notifyIm" :active-value="1" :inactive-value="0" />
            <span class="hint">沟通消息、面试相关提醒</span>
          </el-form-item>
          <el-form-item label="App 推送通知">
            <el-switch v-model="form.notifyPush" :active-value="1" :inactive-value="0" />
            <span class="hint">通过推送通道发送到设备</span>
          </el-form-item>
          <el-form-item label="短信通知">
            <el-switch v-model="form.notifySms" :active-value="1" :inactive-value="0" />
            <span class="hint">重要事项通过短信提醒</span>
          </el-form-item>
          <el-form-item label="营销与活动通知">
            <el-switch v-model="form.notifyMarketing" :active-value="1" :inactive-value="0" />
            <span class="hint">活动优惠、功能上新等</span>
          </el-form-item>
        </el-form>
        <el-button type="primary" :loading="saving" @click="saveSettings">保存设置</el-button>
      </div>

      <el-divider />

      <div class="section">
        <div class="label">账号与安全</div>
        <el-form label-width="130px" style="max-width: 560px">
          <el-form-item label="登录手机号">
            <span>{{ me?.phone || '-' }}</span>
          </el-form-item>
          <el-form-item label="登录密码">
            <el-button size="small" @click="openPwd">修改密码</el-button>
          </el-form-item>
          <el-form-item label="实名认证">
            <template v-if="me?.realNameStatus === 1">
              <el-tag type="success" size="small">已实名认证</el-tag>
            </template>
            <template v-else>
              <el-tag type="info" size="small">未实名</el-tag>
              <el-button size="small" type="primary" style="margin-left: 10px" @click="openRealName">去实名</el-button>
            </template>
          </el-form-item>
          <el-form-item label="注销账号">
            <div style="width: 100%">
              <template v-if="canceling">
                <el-alert
                  type="warning"
                  :closable="false"
                  show-icon
                  :title="`注销申请已提交，将于 ${me?.cancelEffectiveAt || ''} 正式生效（7 天冷静期）`"
                  description="冷静期内可撤销申请；生效后账号将无法登录，请谨慎操作。"
                />
                <el-button size="small" type="primary" plain style="margin-top: 10px" :loading="cancelLoading" @click="onRevokeCancel">
                  撤销注销申请
                </el-button>
              </template>
              <template v-else>
                <el-button size="small" type="danger" plain :loading="cancelLoading" @click="onApplyCancel">申请注销账号</el-button>
                <span class="hint" style="margin-left: 10px">提交后有 7 天冷静期，可随时撤销</span>
              </template>
            </div>
          </el-form-item>
        </el-form>
      </div>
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

    <el-dialog v-model="rnDlg.visible" title="实名认证" width="460px">
      <el-form label-width="80px">
        <el-form-item label="真实姓名">
          <el-input v-model="rnDlg.realName" maxlength="32" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="身份证号">
          <el-input v-model="rnDlg.idCard" maxlength="18" placeholder="18 位身份证号" />
        </el-form-item>
        <div class="muted" style="padding-left: 80px; font-size: 12px">信息将加密存储，仅用于实名核验与账号安全。</div>
      </el-form>
      <template #footer>
        <el-button @click="rnDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="rnDlg.loading" @click="submitRealName">提交认证</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { authApi, jobApi, userApi } from '@/api'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const loading = ref(false)
const saving = ref(false)
const form = reactive<any>({
  hideOnline: 0,
  resumeVisibility: 1,
  notifyIm: 1,
  notifyPush: 1,
  notifySms: 1,
  notifyMarketing: 0
})
const blockedList = ref<{ id: string; name: string }[]>([])
const blockedIds = computed(() => blockedList.value.map((c) => String(c.id)))
const companyKeyword = ref('')
const searching = ref(false)
const searchResults = ref<any[]>([])
const me = computed(() => store.me)
const canceling = computed(() => !!(me.value && me.value.cancelApplyAt && me.value.cancelEffectiveAt))
const cancelLoading = ref(false)

async function load() {
  loading.value = true
  try {
    if (!store.me) {
      try {
        await store.fetchMe()
      } catch {
        /* ignore */
      }
    }
    const s = await userApi.getSetting()
    Object.assign(form, {
      hideOnline: s.hideOnline ?? 0,
      resumeVisibility: s.resumeVisibility ?? 1,
      notifyIm: s.notifyIm ?? 1,
      notifyPush: s.notifyPush ?? 1,
      notifySms: s.notifySms ?? 1,
      notifyMarketing: s.notifyMarketing ?? 0
    })
    const ids: any[] = Array.isArray(s.blockedCompanyIds) ? s.blockedCompanyIds : []
    const resolved: { id: string; name: string }[] = []
    for (const id of ids) {
      let name = `企业 #${id}`
      try {
        const c = await jobApi.companyDetail(String(id))
        if (c && c.name) name = c.name
      } catch {
        /* ignore missing company */
      }
      resolved.push({ id: String(id), name })
    }
    blockedList.value = resolved
  } catch {
    /* 已 toast */
  } finally {
    loading.value = false
  }
}

async function saveSettings() {
  saving.value = true
  try {
    const res = await userApi.updateSetting({
      hideOnline: form.hideOnline,
      resumeVisibility: form.resumeVisibility,
      notifyIm: form.notifyIm,
      notifyPush: form.notifyPush,
      notifySms: form.notifySms,
      notifyMarketing: form.notifyMarketing,
      blockedCompanyIds: blockedList.value.map((c) => c.id)
    })
    if (store.me) store.me.setting = res
    ElMessage.success('设置已保存')
  } catch {
    /* 已 toast */
  } finally {
    saving.value = false
  }
}

async function searchCompany() {
  if (searching.value) return
  searching.value = true
  try {
    const res = await jobApi.searchCompanies({ keyword: companyKeyword.value.trim(), pageSize: 10 })
    searchResults.value = Array.isArray(res) ? res : []
    if (searchResults.value.length === 0) ElMessage.info('未找到匹配的已认证企业')
  } catch {
    searchResults.value = []
  } finally {
    searching.value = false
  }
}
function addBlocked(c: any) {
  const id = String(c.id)
  if (blockedList.value.some((x) => x.id === id)) return
  blockedList.value.push({ id, name: c.name || `企业 #${id}` })
}
function removeBlocked(id: string) {
  blockedList.value = blockedList.value.filter((x) => x.id !== id)
}

const pwdDlg = reactive<any>({ visible: false, loading: false, oldPassword: '', newPassword: '', confirm: '' })
function openPwd() {
  pwdDlg.oldPassword = ''
  pwdDlg.newPassword = ''
  pwdDlg.confirm = ''
  pwdDlg.visible = true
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

const rnDlg = reactive<any>({ visible: false, loading: false, realName: '', idCard: '' })
function openRealName() {
  rnDlg.realName = ''
  rnDlg.idCard = ''
  rnDlg.visible = true
}
async function submitRealName() {
  const realName = String(rnDlg.realName || '').trim()
  const idCard = String(rnDlg.idCard || '').trim()
  if (!/^[\u4e00-\u9fa5A-Za-z·]{2,32}$/.test(realName)) {
    ElMessage.warning('姓名须为 2-32 位中文或字母')
    return
  }
  if (!/^\d{17}[\dXx]$/.test(idCard)) {
    ElMessage.warning('请输入正确的 18 位身份证号')
    return
  }
  rnDlg.loading = true
  try {
    await userApi.submitRealName({ realName, idCard })
    rnDlg.visible = false
    ElMessage.success('实名认证成功')
    await store.fetchMe()
  } catch {
    /* 已 toast */
  } finally {
    rnDlg.loading = false
  }
}

async function onApplyCancel() {
  try {
    await ElMessageBox.confirm(
      '申请注销后进入 7 天冷静期，期间可撤销；冷静期结束后账号将无法登录。确认提交注销申请？',
      '申请注销账号',
      { type: 'warning', confirmButtonText: '确认申请', cancelButtonText: '再想想' }
    )
  } catch {
    return
  }
  cancelLoading.value = true
  try {
    await userApi.applyCancel()
    ElMessage.success('注销申请已提交，7 天内可撤销')
    await store.fetchMe()
  } catch {
    /* 已 toast */
  } finally {
    cancelLoading.value = false
  }
}
async function onRevokeCancel() {
  cancelLoading.value = true
  try {
    await userApi.revokeCancel()
    ElMessage.success('已撤销注销申请')
    await store.fetchMe()
  } catch {
    /* 已 toast */
  } finally {
    cancelLoading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.section { margin-bottom: 8px; }
.label { font-weight: 600; font-size: 16px; margin-bottom: 12px; }
.hint { color: #8fa2a3; font-size: 12px; margin-left: 10px; }
.muted { color: #8fa2a3; font-size: 13px; }
.blocked-list { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 10px; }
.search-row { display: flex; gap: 8px; margin-top: 10px; }
.search-results { margin-top: 8px; border: 1px solid #e8f0f0; border-radius: 8px; padding: 4px 12px; }
.search-item { display: flex; justify-content: space-between; align-items: center; padding: 8px 0; border-bottom: 1px solid #edf4f4; font-size: 14px; }
.search-item:last-child { border-bottom: none; }
</style>
