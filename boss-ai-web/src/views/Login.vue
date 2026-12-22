<template>
  <div class="auth-page">
    <div class="bg-deco deco-a"></div>
    <div class="bg-deco deco-b"></div>
    <div class="auth-shell">
      <section class="brand-side">
        <div class="brand-glow"></div>
        <div class="brand-top">
          <div class="brand-logo">B</div>
          <div class="brand-name"><strong>BOSS AI</strong><span>直聘</span></div>
        </div>

        <div class="hero-copy">
          <span class="hero-badge"><i></i>AI 智能招聘平台</span>
          <h1>好工作，<br /><em>直接聊</em></h1>
          <p class="hero-sub">让求职者与招聘者高效直连，智能匹配更适合你的机会。</p>
          <div class="hero-points">
            <span><i></i>智能职位推荐</span>
            <span><i></i>直聊招聘负责人</span>
            <span><i></i>求职进度实时追踪</span>
          </div>
        </div>

        <div class="job-showcase">
          <div class="job-card card-main">
            <div class="job-head">
              <div class="job-logo">J</div>
              <div class="job-info">
                <h3>Java 后端工程师</h3>
                <p>上海 · 3-5 年 · 本科</p>
              </div>
              <strong class="job-salary">25-40K</strong>
            </div>
            <div class="job-tags">
              <span>五险一金</span>
              <span>年终奖</span>
              <span>双休</span>
            </div>
            <div class="job-foot"><span class="online-dot"></span>招聘者在线 · 平均 5 分钟回复</div>
          </div>

          <div class="job-side">
            <div class="float-card float-a">
              <b>产品经理</b>
              <span>20-35K · 杭州</span>
            </div>
            <div class="float-card float-b">
              <span class="float-check">✓</span>
              <div>
                <b>已投递</b>
                <span>招聘者正在看</span>
              </div>
            </div>
          </div>
        </div>

        <p class="brand-foot">© 2026 BOSS AI 直聘 · 让招聘更简单</p>
      </section>

      <section class="form-side">
        <div class="auth-card">
          <div class="mobile-brand"><i>B</i><span>BOSS AI 直聘</span></div>
          <div class="card-head">
            <h2>{{ tab === 'register' ? '创建你的账号' : '欢迎回来' }}</h2>
            <p>{{ tab === 'register' ? '选择身份，开启智能招聘 / 求职体验' : '登录后继续浏览职位、直聊招聘者' }}</p>
          </div>

          <div class="tab-bar">
            <button type="button" :class="['tab-item', { active: tab === 'password' }]" @click="tab = 'password'">密码登录</button>
            <button type="button" :class="['tab-item', { active: tab === 'sms' }]" @click="tab = 'sms'">验证码登录</button>
            <button type="button" :class="['tab-item', { active: tab === 'register' }]" @click="tab = 'register'">注册</button>
          </div>

          <div v-if="tab === 'password'" class="form-body">
            <div class="field">
              <label class="field-label">手机号</label>
              <el-input v-model="pwdForm.phone" maxlength="11" size="large" placeholder="请输入手机号" />
            </div>
            <div class="field">
              <label class="field-label">密码</label>
              <el-input
                v-model="pwdForm.password"
                type="password"
                show-password
                size="large"
                placeholder="请输入密码"
                @keyup.enter="onLoginPassword"
              />
            </div>
            <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="onLoginPassword">登 录</el-button>
            <p class="switch-line">还没有账号？<button type="button" @click="tab = 'register'">立即注册</button></p>
          </div>

          <div v-else-if="tab === 'sms'" class="form-body">
            <div class="field">
              <label class="field-label">手机号</label>
              <el-input v-model="smsForm.phone" maxlength="11" size="large" placeholder="请输入手机号" />
            </div>
            <div class="field">
              <label class="field-label">验证码</label>
              <div class="code-row">
                <el-input v-model="smsForm.code" maxlength="6" size="large" placeholder="6 位验证码" @keyup.enter="onLoginSms" />
                <el-button class="code-btn" :disabled="countdown > 0" @click="sendSms('login', smsForm.phone)">
                  {{ countdown > 0 ? countdown + 's' : '获取验证码' }}
                </el-button>
              </div>
            </div>
            <div v-if="mockCode" class="mock-tip"><span class="mock-dot"></span>本地 Mock 验证码：<b>{{ mockCode }}</b></div>
            <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="onLoginSms">登 录</el-button>
            <p class="switch-line">还没有账号？<button type="button" @click="tab = 'register'">立即注册</button></p>
          </div>

          <div v-else class="form-body">
            <div class="field">
              <label class="field-label">手机号</label>
              <el-input v-model="regForm.phone" maxlength="11" size="large" placeholder="请输入手机号" />
            </div>
            <div class="field">
              <label class="field-label">验证码</label>
              <div class="code-row">
                <el-input v-model="regForm.code" maxlength="6" size="large" placeholder="6 位验证码" />
                <el-button class="code-btn" :disabled="countdown > 0" @click="sendSms('register', regForm.phone)">
                  {{ countdown > 0 ? countdown + 's' : '获取验证码' }}
                </el-button>
              </div>
            </div>
            <div class="field">
              <label class="field-label">密码 <span class="optional">选填</span></label>
              <el-input v-model="regForm.password" type="password" show-password size="large" placeholder="8-20 位，含字母和数字（可空）" />
            </div>
            <div class="field">
              <label class="field-label">昵称 <span class="optional">选填</span></label>
              <el-input v-model="regForm.nickname" maxlength="32" size="large" placeholder="怎么称呼你" />
            </div>
            <div class="field">
              <label class="field-label">我的身份</label>
              <div class="role-cards">
                <button
                  type="button"
                  :class="['role-card', { active: regForm.roleIntent === 'seeker' }]"
                  @click="regForm.roleIntent = 'seeker'"
                >
                  <span class="role-icon">求</span>
                  <span class="role-info"><b>我是求职者</b><small>找好工作，直接聊 HR</small></span>
                  <span class="role-radio"><i v-if="regForm.roleIntent === 'seeker'">✓</i></span>
                </button>
                <button
                  type="button"
                  :class="['role-card', { active: regForm.roleIntent === 'recruiter' }]"
                  @click="regForm.roleIntent = 'recruiter'"
                >
                  <span class="role-icon recruit">招</span>
                  <span class="role-info"><b>我是招聘者</b><small>发职位，高效招人才</small></span>
                  <span class="role-radio"><i v-if="regForm.roleIntent === 'recruiter'">✓</i></span>
                </button>
              </div>
            </div>
            <div v-if="mockCode" class="mock-tip"><span class="mock-dot"></span>本地 Mock 验证码：<b>{{ mockCode }}</b></div>
            <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="onRegister">注册并登录</el-button>
            <p class="switch-line">已有账号？<button type="button" @click="tab = 'password'">直接登录</button></p>
          </div>

          <div class="agree-row">
            <el-checkbox v-model="agreed" size="small">我已阅读并同意</el-checkbox>
            <a href="/agreement" target="_blank" class="agree-link">《用户服务协议》</a>
            <a href="/privacy" target="_blank" class="agree-link">《隐私政策》</a>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const router = useRouter()
const route = useRoute()

const tab = ref<'password' | 'sms' | 'register'>(route.path === '/register' || route.query.tab === 'register' ? 'register' : 'password')
const agreed = ref(false)
const loading = ref(false)
const countdown = ref(0)
const mockCode = ref('')
let timer: any = null

const pwdForm = reactive({ phone: '', password: '' })
const smsForm = reactive({ phone: '', code: '' })
const regForm = reactive({ phone: '', code: '', password: '', nickname: '', roleIntent: 'seeker' })

const phoneRe = /^1[3-9]\d{9}$/

watch(
  () => route.path,
  (p) => {
    if (p === '/register') tab.value = 'register'
    else if (p === '/login' && route.query.tab !== 'register') tab.value = 'password'
  }
)

function requireAgree() {
  if (!agreed.value) {
    ElMessage.warning('请先阅读并勾选同意《用户服务协议》和《隐私政策》')
    return false
  }
  return true
}

async function sendSms(scene: string, phone: string) {
  if (!phoneRe.test(phone)) {
    ElMessage.warning('请输入正确的手机号')
    return
  }
  try {
    const res = await authApi.sendSms({ phone, scene })
    countdown.value = 60
    timer && clearInterval(timer)
    timer = setInterval(() => {
      countdown.value--
      if (countdown.value <= 0) clearInterval(timer)
    }, 1000)
    mockCode.value = res.mockCode ? (res.mockCode === '888888' ? '888888（万能验证码）' : res.mockCode) : ''
    ElMessage.success('验证码已发送（本地 Mock 模式请查看提示）')
  } catch {
    /* http 层已提示 */
  }
}

async function afterLogin() {
  const redirect = (route.query.redirect as string) || '/home'
  ElMessage.success('登录成功')
  await router.replace(redirect)
}

async function onLoginPassword() {
  loading.value = true
  try {
    await store.loginPassword({ ...pwdForm })
    await afterLogin()
  } catch {
    /* ignore */
  } finally {
    loading.value = false
  }
}

async function onLoginSms() {
  loading.value = true
  try {
    await store.loginSms({ ...smsForm })
    await afterLogin()
  } catch {
    /* ignore */
  } finally {
    loading.value = false
  }
}

async function onRegister() {
  if (!requireAgree()) return
  if (!phoneRe.test(regForm.phone)) {
    ElMessage.warning('请输入正确的手机号')
    return
  }
  if (!/^\d{6}$/.test(regForm.code)) {
    ElMessage.warning('请输入 6 位验证码')
    return
  }
  if (regForm.password && !/^(?=.*[A-Za-z])(?=.*\d).{8,20}$/.test(regForm.password)) {
    ElMessage.warning('密码需为 8-20 位，且同时包含字母和数字')
    return
  }
  loading.value = true
  try {
    await store.register({ ...regForm, password: regForm.password || undefined, nickname: regForm.nickname || undefined })
    await afterLogin()
  } catch {
    /* ignore */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  --brand: #0aa59c;
  --brand-deep: #07857f;
  --el-color-primary: #0aa59c;
  --el-color-primary-light-3: #4dc2ba;
  --el-color-primary-light-5: #85d6d0;
  --el-color-primary-light-7: #b8e8e4;
  --el-color-primary-light-8: #d5f1ef;
  --el-color-primary-light-9: #eefaf9;
  --el-color-primary-dark-2: #07857f;
  position: relative;
  min-height: 100vh;
  padding: 32px;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: linear-gradient(135deg, #eaf6f5 0%, #e7f2fa 55%, #edf8f2 100%);
  color: #23383b;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}
.auth-page *,
.auth-page *::before,
.auth-page *::after {
  box-sizing: border-box;
}

.bg-deco {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.deco-a {
  width: 520px;
  height: 520px;
  top: -220px;
  right: -160px;
  background: radial-gradient(circle, rgba(10, 165, 156, 0.18) 0%, rgba(10, 165, 156, 0) 70%);
}
.deco-b {
  width: 460px;
  height: 460px;
  bottom: -200px;
  left: -140px;
  background: radial-gradient(circle, rgba(47, 128, 237, 0.14) 0%, rgba(47, 128, 237, 0) 70%);
}

.auth-shell {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 1140px;
  min-height: 700px;
  display: grid;
  grid-template-columns: minmax(0, 1.04fr) minmax(0, 0.96fr);
  border-radius: 30px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 34px 90px rgba(11, 59, 67, 0.18), 0 6px 18px rgba(11, 59, 67, 0.06);
}

.brand-side {
  position: relative;
  overflow: hidden;
  padding: 40px 44px 28px;
  display: flex;
  flex-direction: column;
  color: #fff;
  background: linear-gradient(155deg, #062f37 0%, #0a4f56 44%, #0b9a92 100%);
}
.brand-side::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.055) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.055) 1px, transparent 1px);
  background-size: 44px 44px;
  -webkit-mask-image: linear-gradient(135deg, #000 0%, transparent 78%);
  mask-image: linear-gradient(135deg, #000 0%, transparent 78%);
  pointer-events: none;
}
.brand-glow {
  position: absolute;
  width: 420px;
  height: 420px;
  right: -170px;
  bottom: -150px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.32) 0%, rgba(72, 225, 210, 0) 68%);
  pointer-events: none;
}
.brand-top,
.hero-copy,
.job-showcase,
.brand-foot {
  position: relative;
  z-index: 1;
}
.brand-top {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand-logo {
  width: 42px;
  height: 42px;
  border-radius: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  box-shadow: 0 10px 24px rgba(3, 34, 38, 0.35), inset 0 1px 0 rgba(255, 255, 255, 0.35);
  font-size: 23px;
  font-weight: 800;
  font-style: italic;
  letter-spacing: -1px;
}
.brand-name {
  display: flex;
  align-items: center;
  gap: 8px;
}
.brand-name strong {
  font-size: 18px;
  letter-spacing: 0.5px;
}
.brand-name span {
  padding: 3px 8px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.12);
  font-size: 11px;
  letter-spacing: 2px;
  color: rgba(255, 255, 255, 0.86);
}

.hero-copy {
  margin-top: 40px;
}
.hero-badge {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.08);
  color: #9cf0e7;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.8px;
}
.hero-badge i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #5ef0df;
  box-shadow: 0 0 0 4px rgba(94, 240, 223, 0.16);
}
.hero-copy h1 {
  margin: 16px 0 14px;
  font-size: 46px;
  line-height: 1.22;
  font-weight: 800;
  letter-spacing: 1px;
}
.hero-copy h1 em {
  font-style: normal;
  color: #7ff3e7;
}
.hero-sub {
  margin: 0 0 18px;
  max-width: 390px;
  font-size: 14px;
  line-height: 1.75;
  color: rgba(255, 255, 255, 0.76);
}
.hero-points {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 18px;
}
.hero-points span {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.88);
}
.hero-points i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #5ef0df;
}

.job-showcase {
  margin-top: 30px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px;
  gap: 12px;
  align-items: end;
}
.job-card {
  border-radius: 18px;
}
.card-main {
  padding: 17px 18px;
  background: rgba(255, 255, 255, 0.97);
  color: #1a3336;
  box-shadow: 0 20px 44px rgba(2, 28, 32, 0.3);
}
.job-head {
  display: flex;
  align-items: center;
  gap: 10px;
}
.job-logo {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e6f8f6 0%, #d5f1ef 100%);
  color: #078c85;
  font-size: 18px;
  font-weight: 800;
}
.job-info {
  flex: 1;
  min-width: 0;
}
.job-info h3 {
  margin: 0 0 4px;
  font-size: 14.5px;
  font-weight: 700;
  color: #143033;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.job-info p {
  margin: 0;
  font-size: 11.5px;
  color: #87999a;
  white-space: nowrap;
}
.job-salary {
  flex-shrink: 0;
  font-size: 15px;
  font-weight: 800;
  color: #f08a1d;
  letter-spacing: -0.2px;
}
.job-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 13px;
}
.job-tags span {
  padding: 4px 8px;
  border-radius: 6px;
  background: #f1f7f7;
  color: #5d7476;
  font-size: 10.5px;
}
.job-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding-top: 11px;
  border-top: 1px dashed #e6efef;
  font-size: 10.5px;
  color: #7b9092;
}
.online-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.14);
}
.job-side {
  display: grid;
  gap: 10px;
}
.float-card {
  padding: 12px 13px;
  border-radius: 14px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  background: rgba(255, 255, 255, 0.13);
  backdrop-filter: blur(8px);
}
.float-card b {
  display: block;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
}
.float-card span {
  display: block;
  margin-top: 3px;
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.72);
}
.float-b {
  display: flex;
  align-items: center;
  gap: 9px;
  background: rgba(255, 255, 255, 0.96);
  border-color: transparent;
  box-shadow: 0 12px 26px rgba(2, 28, 32, 0.18);
}
.float-b b {
  color: #133235;
}
.float-b span {
  color: #7d9294;
}
.float-check {
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  border-radius: 50%;
  display: flex !important;
  align-items: center;
  justify-content: center;
  margin-top: 0 !important;
  background: linear-gradient(135deg, #2bd2c4, #0aa59c);
  color: #fff !important;
  font-size: 13px !important;
  font-weight: 700;
}

.brand-foot {
  margin: auto 0 0;
  padding-top: 20px;
  font-size: 11.5px;
  letter-spacing: 1px;
  color: rgba(255, 255, 255, 0.45);
}

.form-side {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36px 46px;
  background: linear-gradient(180deg, #ffffff 0%, #f9fcfc 100%);
}
.auth-card {
  width: 100%;
  max-width: 392px;
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 8px;
  margin-bottom: 20px;
  font-size: 13px;
  font-weight: 700;
  color: #0b6f6b;
  letter-spacing: 0.5px;
}
.mobile-brand i {
  width: 28px;
  height: 28px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9, #0aa59c);
  color: #fff;
  font-style: italic;
  font-weight: 800;
  font-size: 15px;
}
.card-head {
  margin-bottom: 22px;
}
.card-head h2 {
  margin: 0 0 7px;
  font-size: 27px;
  line-height: 1.3;
  font-weight: 800;
  color: #123135;
  letter-spacing: 0.5px;
}
.card-head p {
  margin: 0;
  font-size: 13px;
  color: #7b8f91;
}

.tab-bar {
  display: flex;
  gap: 4px;
  padding: 5px;
  margin-bottom: 22px;
  border-radius: 13px;
  background: #f1f7f7;
}
.tab-item {
  flex: 1;
  height: 36px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #667c7e;
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;
  font-family: inherit;
}
.tab-item:hover {
  color: #078f88;
}
.tab-item.active {
  background: #fff;
  color: #078a84;
  font-weight: 700;
  box-shadow: 0 4px 12px rgba(7, 138, 132, 0.12);
}

.form-body {
  animation: fade-in 0.22s ease;
}
@keyframes fade-in {
  from {
    opacity: 0;
    transform: translateY(4px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.field {
  margin-bottom: 14px;
}
.field-label {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 7px;
  font-size: 13px;
  font-weight: 600;
  color: #3d5557;
}
.optional {
  font-size: 11px;
  font-weight: 400;
  color: #9fb0b1;
}
.form-body :deep(.el-input__wrapper) {
  height: 44px;
  padding: 1px 13px;
  border-radius: 12px;
  background: #f6fafa;
  box-shadow: 0 0 0 1px #dfeceb inset;
  transition: box-shadow 0.2s ease, background 0.2s ease;
}
.form-body :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #b9ddda inset;
}
.form-body :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1.5px #0aa59c inset, 0 0 0 4px rgba(10, 165, 156, 0.12);
}
.form-body :deep(.el-input__inner) {
  height: 42px;
  font-size: 14px;
  color: #173537;
}
.form-body :deep(.el-input__inner::placeholder) {
  color: #a3b4b6;
}

.code-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.code-row :deep(.el-input) {
  flex: 1;
}
.code-btn {
  height: 44px;
  min-width: 112px;
  margin: 0 !important;
  padding: 0 14px;
  border-radius: 12px !important;
  border: 1px solid #cbe9e6 !important;
  background: #effaf9 !important;
  color: #078f88 !important;
  font-size: 13px;
  font-weight: 600;
  transition: background 0.2s ease, border-color 0.2s ease;
}
.code-btn:hover:not(.is-disabled) {
  background: #e2f6f4 !important;
  border-color: #9eddd7 !important;
}
.code-btn.is-disabled {
  background: #f4f8f8 !important;
  border-color: #e3eded !important;
  color: #9fb1b2 !important;
}

.mock-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0 0 14px;
  padding: 9px 12px;
  border-radius: 10px;
  background: #effaf5;
  border: 1px solid #cdeeda;
  color: #178a5a;
  font-size: 12.5px;
  line-height: 1.5;
}
.mock-tip b {
  color: #0d7a4c;
  font-weight: 700;
  letter-spacing: 0.3px;
}
.mock-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #2fbf71;
}

.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  border: none !important;
  border-radius: 12px !important;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%) !important;
  color: #fff !important;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 1px;
  box-shadow: 0 12px 24px rgba(10, 165, 156, 0.24);
  transition: transform 0.2s ease, filter 0.2s ease, box-shadow 0.2s ease;
}
.submit-btn:hover {
  filter: brightness(1.04);
  transform: translateY(-1px);
  box-shadow: 0 14px 28px rgba(10, 165, 156, 0.3);
}
.submit-btn:active {
  transform: translateY(0);
}

.switch-line {
  margin: 14px 0 0;
  text-align: center;
  font-size: 12.5px;
  color: #8a9b9c;
}
.switch-line button {
  padding: 0 2px;
  border: none;
  background: transparent;
  color: #078f88;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
}
.switch-line button:hover {
  text-decoration: underline;
}

.role-cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.role-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 13px;
  border: 1.5px solid #e2efef;
  background: #f8fbfb;
  cursor: pointer;
  text-align: left;
  transition: all 0.2s ease;
  font-family: inherit;
}
.role-card:hover {
  border-color: #9eddd7;
}
.role-card.active {
  border-color: #0aa59c;
  background: #f0fbfa;
  box-shadow: 0 6px 16px rgba(10, 165, 156, 0.1);
}
.role-icon {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #e2f6f4;
  color: #078c85;
  font-size: 13px;
  font-weight: 700;
}
.role-icon.recruit {
  background: #fff2df;
  color: #d17a08;
}
.role-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}
.role-info b {
  font-size: 12.5px;
  font-weight: 700;
  color: #1b3538;
  white-space: nowrap;
}
.role-info small {
  margin-top: 2px;
  font-size: 10px;
  color: #8a9d9e;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.role-radio {
  width: 16px;
  height: 16px;
  flex-shrink: 0;
  border-radius: 50%;
  border: 1.5px solid #c9dbdb;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #fff;
  transition: all 0.2s ease;
}
.role-card.active .role-radio {
  border-color: #0aa59c;
  background: #0aa59c;
}
.role-radio i {
  font-style: normal;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.agree-row {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #edf3f3;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 2px;
  font-size: 12px;
  color: #909399;
  --el-checkbox-checked-bg-color: #0aa59c;
  --el-checkbox-checked-input-border-color: #0aa59c;
  --el-checkbox-input-border-color-hover: #0aa59c;
}
.agree-row :deep(.el-checkbox) {
  height: auto;
  margin-right: 2px;
}
.agree-row :deep(.el-checkbox__label) {
  font-size: 12px;
  color: #7f9192;
  padding-left: 6px;
}
.agree-row :deep(.el-checkbox__inner) {
  border-radius: 4px;
}
.agree-link {
  color: #078f88;
  font-size: 12px;
  transition: color 0.2s ease;
}
.agree-link:hover {
  color: #056e69;
  text-decoration: underline;
}

@media (max-width: 980px) {
  .auth-page {
    align-items: flex-start;
    padding: 20px 14px;
  }
  .auth-shell {
    grid-template-columns: 1fr;
    max-width: 460px;
    min-height: 0;
    margin: auto 0;
  }
  .brand-side {
    display: none;
  }
  .form-side {
    padding: 32px 28px 28px;
  }
  .mobile-brand {
    display: inline-flex;
  }
}

@media (max-width: 420px) {
  .form-side {
    padding: 26px 20px 24px;
  }
  .tab-item {
    font-size: 12.5px;
  }
  .role-cards {
    gap: 8px;
  }
  .role-card {
    padding: 8px;
  }
  .role-info small {
    display: none;
  }
}
</style>
