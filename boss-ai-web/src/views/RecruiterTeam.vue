<template>
  <div class="page-card">
    <el-card v-loading="loading">
      <template #header>
        <div class="head-row">
          <span>团队成员管理</span>
          <div style="display: flex; gap: 8px; align-items: center">
            <el-tag v-if="data.myRoleText" :type="data.isAdmin ? 'success' : 'info'">我的角色：{{ data.myRoleText }}</el-tag>
            <el-button @click="load">刷新</el-button>
            <el-button v-if="data.isAdmin" type="primary" @click="openInvite">邀请成员</el-button>
          </div>
        </div>
      </template>

      <el-result v-if="loaded && error" title="暂无法查看团队" :sub-title="error">
        <template #extra>
          <el-button type="primary" @click="$router.push('/recruiter/onboarding')">前往企业入驻认证</el-button>
        </template>
      </el-result>

      <template v-else>
        <el-alert v-if="data.company" type="info" show-icon :closable="false" style="margin-bottom: 14px">
          <template #title>
            {{ data.company.name }} · 共 {{ data.total ?? 0 }} 名成员（含管理员）
            <span v-if="!data.isAdmin"> · 仅企业管理员可邀请、调整或移除成员</span>
          </template>
        </el-alert>

        <el-table :data="data.members || []" v-loading="loading" border>
          <el-table-column label="成员" min-width="180">
            <template #default="{ row }">
              <div style="font-weight: 600">
                {{ row.realName || row.nickname || '-' }}
                <el-tag v-if="row.isSelf" size="small" type="primary" style="margin-left: 6px">我</el-tag>
              </div>
              <div class="muted">昵称：{{ row.nickname || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="职位" prop="positionTitle" min-width="140">
            <template #default="{ row }">{{ row.positionTitle || '-' }}</template>
          </el-table-column>
          <el-table-column label="手机" width="130">
            <template #default="{ row }">{{ row.phone || '-' }}</template>
          </el-table-column>
          <el-table-column label="角色" width="130">
            <template #default="{ row }">
              <el-tag :type="row.memberRole === 1 ? 'success' : row.memberRole === 2 ? '' : 'info'" size="small">{{ row.memberRoleText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="加入时间" width="160">
            <template #default="{ row }">{{ row.joinedAt || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <template v-if="data.isAdmin && !row.isSelf && row.memberRole !== 1">
                <el-button link type="primary" size="small" @click="openRole(row)">调整角色</el-button>
                <el-button link type="warning" size="small" @click="onTransfer(row)">转让管理员</el-button>
                <el-button link type="danger" size="small" @click="onRemove(row)">移除</el-button>
              </template>
              <span v-else class="muted">{{ row.isSelf ? '当前账号' : row.memberRole === 1 ? '企业管理员' : '-' }}</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="muted" style="margin-top: 12px">
          提示：邀请仅支持已注册的手机号，被邀请人需重新登录后生效并获得招聘者身份；企业管理员仅可通过「转让管理员」变更。
        </div>
      </template>
    </el-card>

    <el-dialog v-model="inviteDlg.visible" title="邀请成员" width="480px">
      <el-form label-width="90px">
        <el-form-item label="手机号" required>
          <el-input v-model="inviteDlg.phone" maxlength="11" placeholder="已注册用户的手机号" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="inviteDlg.realName" maxlength="32" placeholder="成员真实姓名" />
        </el-form-item>
        <el-form-item label="职位头衔">
          <el-input v-model="inviteDlg.positionTitle" maxlength="64" placeholder="如：HRBP / 技术面试官" />
        </el-form-item>
        <el-form-item label="角色" required>
          <el-radio-group v-model="inviteDlg.memberRole">
            <el-radio :label="2">HR</el-radio>
            <el-radio :label="3">面试官</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inviteDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="inviteDlg.loading" @click="submitInvite">确认邀请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="roleDlg.visible" title="调整成员角色" width="420px">
      <el-form label-width="80px">
        <el-form-item label="成员">{{ roleDlg.name }}</el-form-item>
        <el-form-item label="角色">
          <el-radio-group v-model="roleDlg.memberRole">
            <el-radio :label="2">HR</el-radio>
            <el-radio :label="3">面试官</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDlg.visible = false">取消</el-button>
        <el-button type="primary" :loading="roleDlg.loading" @click="submitRole">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '@/api'

const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const data = ref<any>({ company: null, myRole: null, myRoleText: '', isAdmin: false, members: [], total: 0 })

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await userApi.companyTeam()
    data.value = res || { company: null, isAdmin: false, members: [], total: 0 }
  } catch (e: any) {
    error.value = e?.message || '请先完成企业认证并绑定企业后再管理团队'
    data.value = { company: null, myRole: null, myRoleText: '', isAdmin: false, members: [], total: 0 }
  } finally {
    loading.value = false
    loaded.value = true
  }
}

const inviteDlg = reactive<any>({ visible: false, loading: false, phone: '', realName: '', positionTitle: '', memberRole: 2 })
function openInvite() {
  Object.assign(inviteDlg, { visible: true, loading: false, phone: '', realName: '', positionTitle: '', memberRole: 2 })
}
async function submitInvite() {
  const phone = String(inviteDlg.phone || '').trim()
  const realName = String(inviteDlg.realName || '').trim()
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    ElMessage.warning('请填写正确的 11 位手机号')
    return
  }
  if (!realName) {
    ElMessage.warning('请填写成员姓名')
    return
  }
  inviteDlg.loading = true
  try {
    const res = await userApi.inviteMember({
      phone,
      realName,
      positionTitle: String(inviteDlg.positionTitle || '').trim() || undefined,
      memberRole: inviteDlg.memberRole
    })
    data.value = res
    inviteDlg.visible = false
    ElMessage.success('邀请成功，成员已加入团队')
  } catch {
    /* 已 toast */
  } finally {
    inviteDlg.loading = false
  }
}

const roleDlg = reactive<any>({ visible: false, loading: false, memberId: '', name: '', memberRole: 2 })
function openRole(row: any) {
  Object.assign(roleDlg, {
    visible: true, loading: false, memberId: String(row.memberId),
    name: row.realName || row.nickname || '', memberRole: row.memberRole === 3 ? 3 : 2
  })
}
async function submitRole() {
  roleDlg.loading = true
  try {
    const res = await userApi.updateMemberRole(roleDlg.memberId, { memberRole: roleDlg.memberRole })
    data.value = res
    roleDlg.visible = false
    ElMessage.success('角色已更新')
  } catch {
    /* 已 toast */
  } finally {
    roleDlg.loading = false
  }
}

async function onTransfer(row: any) {
  const name = row.realName || row.nickname || '该成员'
  try {
    await ElMessageBox.confirm(`确定将企业管理员转让给「${name}」？转让后你的角色将变为 HR。`, '转让管理员', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res = await userApi.transferAdmin({ userId: String(row.userId) })
    data.value = res
    ElMessage.success('管理员已转让')
  } catch {
    /* 已 toast */
  }
}

async function onRemove(row: any) {
  const name = row.realName || row.nickname || '该成员'
  try {
    await ElMessageBox.confirm(`确定将「${name}」移出团队？移除后其招聘者身份将失效。`, '移除成员', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res = await userApi.removeMember(String(row.memberId))
    data.value = res
    ElMessage.success('已移除成员')
  } catch {
    /* 已 toast */
  }
}

onMounted(load)
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #8fa2a3; font-size: 12px; }
</style>
