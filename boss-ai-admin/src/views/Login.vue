<template>
  <div class="login-page">
    <div class="bg-orb orb-a"></div>
    <div class="bg-orb orb-b"></div>
    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-glow"></div>
        <div class="brand-top">
          <div class="brand-mark"><span>B</span></div>
          <div class="brand-name">
            <strong>BOSS AI</strong>
            <span>直聘 · 管理后台</span>
          </div>
        </div>

        <div class="brand-hero">
          <p class="eyebrow">RECRUITMENT OPERATIONS CONSOLE</p>
          <h1>智能招聘<br />高效运营每一环</h1>
          <p class="hero-desc">职位审核、企业认证、风险治理、交易对账与数据洞察，一站式掌控平台运行。</p>
          <ul class="feature-list">
            <li><i></i>内容审核与风控处置闭环</li>
            <li><i></i>企业、职位、用户全链路管理</li>
            <li><i></i>交易订单、退款与收入数据看板</li>
          </ul>
        </div>

        <div class="brand-bottom">
          <div class="stat-row">
            <div class="stat-item"><b>12</b><span>核心服务</span></div>
            <div class="stat-item"><b>7×24</b><span>安全护航</span></div>
            <div class="stat-item"><b>AI</b><span>智能匹配</span></div>
          </div>
          <p class="brand-foot">BOSS AI 直聘 · 让招聘更简单</p>
        </div>
      </section>

      <section class="form-panel">
        <div class="login-card">
          <div class="card-head">
            <span class="mobile-brand"><i>B</i>BOSS AI 直聘 · 管理后台</span>
            <h2>欢迎回来</h2>
            <p>使用管理员账号登录运营控制台</p>
          </div>

          <el-form label-width="0" class="login-form" @submit.prevent>
            <div class="field">
              <label class="field-label">管理员账号</label>
              <el-form-item>
                <el-input v-model="form.username" size="large" placeholder="请输入管理员账号" />
              </el-form-item>
            </div>

            <div class="field">
              <label class="field-label">登录密码</label>
              <el-form-item>
                <el-input
                  v-model="form.password"
                  type="password"
                  show-password
                  size="large"
                  placeholder="请输入登录密码"
                  @keyup.enter="onLogin"
                />
              </el-form-item>
            </div>

            <div v-if="captcha.imageBase64" class="field">
              <label class="field-label">图形验证码</label>
              <div class="captcha-row">
                <el-input v-model="form.captchaCode" size="large" placeholder="请输入右侧验证码" @keyup.enter="onLogin" />
                <button type="button" class="captcha-box" title="点击刷新验证码" @click="loadCaptcha">
                  <img :src="captcha.imageBase64" alt="图形验证码" />
                </button>
              </div>
              <p class="captcha-tip">看不清？点击图片可刷新验证码</p>
            </div>

            <el-button class="login-btn" type="primary" size="large" :loading="loading" @click="onLogin">
              登录控制台
            </el-button>
          </el-form>

          <div class="hint-card">
            <span class="hint-dot"></span>
            <span>默认账号 <b>admin</b> / <b>Admin@123</b>，首次登录后请及时修改密码</span>
          </div>

          <p class="card-foot">BOSS AI 直聘管理后台 · 仅限授权人员访问</p>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api/http'
import { useAdminStore } from '@/stores/admin'

const store = useAdminStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'admin', password: '', captchaCode: '' })
const captcha = reactive({ captchaId: '', imageBase64: '' })

async function loadCaptcha() {
  try {
    const res = await authApi.captcha()
    captcha.captchaId = res.captchaId
    captcha.imageBase64 = res.imageBase64
  } catch {
    /* 图形验证码为可选能力，加载失败不阻塞登录 */
  }
}

async function onLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    await store.login({
      username: form.username,
      password: form.password,
      captchaId: captcha.captchaId || undefined,
      captchaCode: form.captchaCode || undefined
    })
    ElMessage.success('登录成功')
    router.replace('/dashboard')
  } catch {
    loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<style scoped>
.login-page {
  --brand: #0aa59c;
  --brand-deep: #07857f;
  --brand-ink: #0b3b43;
  --el-color-primary: #0aa59c;
  --el-color-primary-light-3: #4dc2ba;
  --el-color-primary-light-5: #85d6d0;
  --el-color-primary-light-7: #b8e8e4;
  --el-color-primary-light-8: #d5f1ef;
  --el-color-primary-light-9: #eefaf9;
  --el-color-primary-dark-2: #07857f;
  position: relative;
  height: 100%;
  min-height: 100vh;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 32px;
  box-sizing: border-box;
  overflow: auto;
  background: linear-gradient(135deg, #eef7f7 0%, #e4f0f6 52%, #eef8f4 100%);
  color: #23383b;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}
.login-page * {
  box-sizing: border-box;
}

.bg-orb {
  position: fixed;
  border-radius: 50%;
  pointer-events: none;
  filter: blur(8px);
}
.orb-a {
  width: 420px;
  height: 420px;
  top: -160px;
  right: -120px;
  background: radial-gradient(circle, rgba(10, 165, 156, 0.2) 0%, rgba(10, 165, 156, 0) 70%);
}
.orb-b {
  width: 380px;
  height: 380px;
  bottom: -150px;
  left: -110px;
  background: radial-gradient(circle, rgba(47, 128, 237, 0.14) 0%, rgba(47, 128, 237, 0) 70%);
}

.login-shell {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 1080px;
  min-height: 640px;
  margin: auto;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(400px, 0.95fr);
  border-radius: 28px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 30px 80px rgba(11, 59, 67, 0.18), 0 4px 16px rgba(11, 59, 67, 0.06);
}

.brand-panel {
  position: relative;
  overflow: hidden;
  padding: 44px 46px 36px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  color: #fff;
  background: linear-gradient(150deg, #072f37 0%, #0a4f56 46%, #0b8e88 100%);
}
.brand-panel::before {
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
  width: 360px;
  height: 360px;
  right: -150px;
  bottom: -130px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.32) 0%, rgba(72, 225, 210, 0) 68%);
  pointer-events: none;
}
.brand-top,
.brand-hero,
.brand-bottom {
  position: relative;
  z-index: 1;
}
.brand-top {
  display: flex;
  align-items: center;
  gap: 14px;
}
.brand-mark {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%);
  box-shadow: 0 10px 24px rgba(3, 34, 38, 0.35), inset 0 1px 0 rgba(255, 255, 255, 0.35);
  font-size: 24px;
  font-weight: 800;
  font-style: italic;
  letter-spacing: -1px;
}
.brand-name {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}
.brand-name strong {
  font-size: 18px;
  letter-spacing: 0.5px;
}
.brand-name span {
  margin-top: 2px;
  font-size: 12px;
  letter-spacing: 2px;
  color: rgba(255, 255, 255, 0.68);
}

.brand-hero {
  padding: 26px 0 16px;
}
.eyebrow {
  margin: 0 0 16px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.08);
  color: #9cf0e7;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 1.6px;
}
.brand-hero h1 {
  margin: 0 0 16px;
  font-size: 40px;
  line-height: 1.24;
  font-weight: 800;
  letter-spacing: 1px;
}
.hero-desc {
  margin: 0 0 24px;
  max-width: 430px;
  font-size: 14px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.76);
}
.feature-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 12px;
}
.feature-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13.5px;
  color: rgba(255, 255, 255, 0.9);
}
.feature-list i {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  flex-shrink: 0;
  position: relative;
  background: rgba(80, 224, 211, 0.18);
  border: 1px solid rgba(80, 224, 211, 0.5);
}
.feature-list i::after {
  content: '';
  position: absolute;
  left: 5.5px;
  top: 3px;
  width: 4px;
  height: 8px;
  border: solid #7ff3e7;
  border-width: 0 1.6px 1.6px 0;
  transform: rotate(42deg);
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-bottom: 18px;
}
.stat-item {
  padding: 14px 16px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.13);
  backdrop-filter: blur(6px);
}
.stat-item b {
  display: block;
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: #fff;
}
.stat-item span {
  display: block;
  margin-top: 4px;
  font-size: 11.5px;
  color: rgba(255, 255, 255, 0.62);
}
.brand-foot {
  margin: 0;
  font-size: 11.5px;
  letter-spacing: 1px;
  color: rgba(255, 255, 255, 0.45);
}

.form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 44px 48px;
  background: linear-gradient(180deg, #ffffff 0%, #f9fcfc 100%);
}
.login-card {
  width: 100%;
  max-width: 372px;
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 8px;
  margin-bottom: 22px;
  font-size: 13px;
  font-weight: 600;
  color: #0b6f6b;
  letter-spacing: 0.5px;
}
.mobile-brand i {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9, #0aa59c);
  color: #fff;
  font-style: italic;
  font-weight: 800;
  font-size: 14px;
}
.card-head {
  margin-bottom: 28px;
}
.card-head h2 {
  margin: 0 0 8px;
  font-size: 28px;
  line-height: 1.3;
  font-weight: 800;
  color: #123135;
  letter-spacing: 0.5px;
}
.card-head p {
  margin: 0;
  font-size: 13.5px;
  color: #7b8f91;
}

.field {
  margin-bottom: 18px;
}
.field-label {
  display: block;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 600;
  color: #3d5557;
}
.login-form :deep(.el-form-item) {
  margin-bottom: 0;
}
.login-form :deep(.el-input__wrapper) {
  height: 46px;
  padding: 1px 14px;
  border-radius: 12px;
  background: #f6fafa;
  box-shadow: 0 0 0 1px #dfeceb inset;
  transition: box-shadow 0.2s ease, background 0.2s ease;
}
.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #b9ddda inset;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1.5px #0aa59c inset, 0 0 0 4px rgba(10, 165, 156, 0.12);
}
.login-form :deep(.el-input__inner) {
  height: 44px;
  font-size: 14px;
  color: #173537;
}
.login-form :deep(.el-input__inner::placeholder) {
  color: #a3b4b6;
}

.captcha-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.captcha-row :deep(.el-input) {
  flex: 1;
}
.captcha-box {
  width: 122px;
  height: 46px;
  flex-shrink: 0;
  padding: 0;
  border-radius: 12px;
  border: 1px solid #dfeceb;
  background: #f6fafa;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.captcha-box:hover {
  border-color: #7fd3cc;
  box-shadow: 0 0 0 3px rgba(10, 165, 156, 0.1);
}
.captcha-box img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.captcha-tip {
  margin: 6px 0 0;
  font-size: 11.5px;
  color: #9aacad;
}

.login-btn {
  width: 100%;
  height: 48px;
  margin-top: 6px;
  border: none !important;
  border-radius: 12px !important;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%) !important;
  color: #fff !important;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 1px;
  box-shadow: 0 12px 24px rgba(10, 165, 156, 0.26);
  transition: transform 0.2s ease, filter 0.2s ease, box-shadow 0.2s ease;
}
.login-btn:hover {
  filter: brightness(1.04);
  transform: translateY(-1px);
  box-shadow: 0 14px 28px rgba(10, 165, 156, 0.32);
}
.login-btn:active {
  transform: translateY(0);
}

.hint-card {
  margin-top: 22px;
  padding: 12px 14px;
  display: flex;
  align-items: flex-start;
  gap: 9px;
  border-radius: 12px;
  background: #f2fbfa;
  border: 1px solid #d9f0ed;
  font-size: 12px;
  line-height: 1.65;
  color: #68807f;
}
.hint-dot {
  width: 7px;
  height: 7px;
  margin-top: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #0aa59c;
  box-shadow: 0 0 0 4px rgba(10, 165, 156, 0.12);
}
.hint-card b {
  color: #0b6f6b;
  font-weight: 700;
}
.card-foot {
  margin: 22px 0 0;
  text-align: center;
  font-size: 11.5px;
  color: #a4b3b4;
  letter-spacing: 0.5px;
}

@media (max-width: 920px) {
  .login-page {
    padding: 28px 18px;
  }
  .login-shell {
    grid-template-columns: 1fr;
    max-width: 440px;
    min-height: 0;
    margin: auto 0;
  }
  .brand-panel {
    display: none;
  }
  .form-panel {
    padding: 36px 30px 32px;
  }
  .mobile-brand {
    display: inline-flex;
  }
}
</style>
