<template>
  <div class="home-page">
    <section class="hero">
      <div class="hero-grid"></div>
      <div class="hero-glow glow-a"></div>
      <div class="hero-glow glow-b"></div>
      <div class="hero-inner">
        <div class="hero-copy">
          <div class="hero-kicker">
            <span class="kicker-dot"></span>
            AI 智能招聘平台 · 让好工作更快找到你
          </div>

          <div class="hero-user">
            <template v-if="store.isLogin">
              <span class="hello">你好，{{ store.me?.nickname || '用户' }}</span>
              <span v-for="r in store.me?.roles || []" :key="r" class="role-pill">{{ roleLabel(r) }}</span>
            </template>
            <span v-else class="hello is-guest">欢迎来到 BOSS AI 直聘</span>
          </div>

          <h1>好工作，<em>直接聊</em></h1>
          <p class="hero-sub">
            {{
              store.isLogin
                ? '欢迎回来，继续发现更适合你的机会，和招聘者实时沟通。'
                : '百万优质职位与招聘者直连，智能匹配、极速反馈，开启高效求职体验。'
            }}
          </p>

          <div class="search-box">
            <div class="search-field keyword-field">
              <span class="search-icon"></span>
              <input
                v-model="keyword"
                class="keyword-input"
                type="text"
                placeholder="搜索职位、公司或关键词，如 Java、产品经理"
                @keyup.enter="doSearch"
              />
            </div>
            <div class="search-field city-field">
              <select v-model="cityCode" class="city-select" aria-label="选择城市">
                <option value="">全国</option>
                <option v-for="c in cities" :key="c.code" :value="c.code">{{ c.name }}</option>
              </select>
            </div>
            <button type="button" class="search-submit" @click="doSearch">搜索职位</button>
          </div>

          <div class="hot-row">
            <span class="hot-label">热门搜索</span>
            <button v-for="k in hotKeywords" :key="k" type="button" class="hot-chip" @click="quickSearch(k)">
              {{ k }}
            </button>
          </div>
        </div>

        <div class="hero-visual">
          <div class="visual-card main-card" @click="router.push('/jobs')">
            <div class="vc-top">
              <span class="vc-tag">推荐职位</span>
              <span class="vc-live"><i></i>招聘者在线</span>
            </div>
            <div class="vc-job">
              <div class="vc-logo">J</div>
              <div class="vc-info">
                <b>Java 后端工程师</b>
                <span>上海 · 3-5 年 · 本科</span>
              </div>
              <strong>25-40K</strong>
            </div>
            <div class="vc-tags">
              <span>五险一金</span>
              <span>年终奖</span>
              <span>弹性工作</span>
            </div>
            <div class="vc-foot">
              <span class="vc-avatar">HR</span>
              <span>招聘者 · 刚刚活跃</span>
              <span class="vc-chat">立即沟通 →</span>
            </div>
          </div>
          <div class="visual-float float-one">
            <span class="vf-icon">✓</span>
            <div>
              <b>已投递</b>
              <small>招聘者正在查看</small>
            </div>
          </div>
          <div class="visual-float float-two">
            <span class="vf-ai">AI</span>
            <div>
              <b>智能匹配</b>
              <small>为你推荐更合适的职位</small>
            </div>
          </div>
        </div>

        <div class="hero-stats">
          <div class="hero-stat">
            <b>{{ totalJobs || '—' }}</b>
            <span>在招职位</span>
          </div>
          <div class="hero-stat">
            <b>7×24</b>
            <span>实时直聊</span>
          </div>
          <div class="hero-stat">
            <b>AI</b>
            <span>智能推荐</span>
          </div>
          <div class="hero-stat">
            <b>全流程</b>
            <span>投递至面试</span>
          </div>
        </div>
      </div>
    </section>

    <div class="home-body">
      <section class="section">
        <div class="section-head">
          <div>
            <h2>热门职位分类</h2>
            <p>找到适合你的职业方向，快速筛选心仪岗位</p>
          </div>
          <button type="button" class="link-more" @click="router.push('/jobs')">全部职位 →</button>
        </div>
        <div class="category-grid">
          <button
            v-for="c in categoryCards"
            :key="c.key"
            type="button"
            class="category-card"
            @click="goCategory(c)"
          >
            <span class="cat-icon" :class="'tone-' + c.tone">{{ c.glyph }}</span>
            <span class="cat-info">
              <b>{{ c.name }}</b>
              <small>{{ c.parentName }}</small>
            </span>
            <span class="cat-arrow">→</span>
          </button>
        </div>
      </section>

      <section class="section">
        <div class="section-head">
          <div>
            <h2>热门职位</h2>
            <p>精选在招岗位，直接和招聘者沟通</p>
          </div>
          <div class="section-side">
            <span v-if="totalJobs > 0" class="section-count">共 {{ totalJobs }} 个在招职位</span>
            <button type="button" class="link-more" @click="router.push('/jobs')">查看更多 →</button>
          </div>
        </div>

        <div v-if="jobsLoading" class="jobs-grid">
          <div v-for="i in 3" :key="i" class="skeleton-card">
            <span class="skeleton-line w60"></span>
            <span class="skeleton-line w40"></span>
            <span class="skeleton-line w80"></span>
            <span class="skeleton-line w50"></span>
          </div>
        </div>

        <div v-else-if="hotJobs.length" class="jobs-grid">
          <div
            v-for="job in hotJobs.slice(0, 6)"
            :key="job.id"
            class="job-card"
            role="button"
            tabindex="0"
            @click="goJob(job)"
            @keyup.enter="goJob(job)"
          >
            <div class="job-head">
              <div class="job-main">
                <div class="job-title-row">
                  <h3>{{ job.title }}</h3>
                  <span v-if="job.urgentUntil" class="job-flag urgent">急招</span>
                  <span v-if="job.topUntil" class="job-flag top">置顶</span>
                </div>
                <p class="job-salary">{{ salaryText(job) }}</p>
              </div>
              <div class="job-logo">{{ (job.companyShortName || job.companyName || '企').slice(0, 1) }}</div>
            </div>
            <div class="job-meta">
              <span>{{ cityName(job.cityCode) }}</span>
              <span v-if="job.businessArea">{{ job.businessArea }}</span>
              <span>{{ expText(job.experienceCode) }}</span>
              <span>{{ degreeText(job.degreeCode) }}</span>
              <span>{{ jobTypeText(job.jobType) }}</span>
            </div>
            <div class="job-company">
              <b>{{ job.companyName || '知名企业' }}</b>
              <span v-if="job.categoryName" class="job-cat">{{ job.categoryName }}</span>
            </div>
            <div v-if="job.benefits.length" class="job-benefits">
              <span v-for="b in job.benefits.slice(0, 5)" :key="b">{{ b }}</span>
            </div>
            <div class="job-foot">
              <span class="job-hint">直接和招聘者沟通，快速反馈</span>
              <span class="job-more">查看详情 →</span>
            </div>
          </div>
        </div>

        <div v-else class="jobs-empty">
          <div class="empty-mark">职</div>
          <b>暂无在招职位</b>
          <span>职位正在持续上新，先去看看全部职位吧</span>
          <button type="button" class="empty-btn" @click="router.push('/jobs')">前往职位大厅</button>
        </div>
      </section>

      <section class="section">
        <div class="section-head">
          <div>
            <h2>高效求职，每一步都省心</h2>
            <p>从发现职位到拿到 Offer，全流程在线完成</p>
          </div>
        </div>
        <div class="feature-grid">
          <button
            v-for="f in quickEntries"
            :key="f.title"
            type="button"
            class="feature-card"
            @click="f.action()"
          >
            <span class="feature-icon" :class="'tone-' + f.tone">{{ f.glyph }}</span>
            <span class="feature-body">
              <b>{{ f.title }}</b>
              <small>{{ f.desc }}</small>
            </span>
          </button>
        </div>
        <p class="demo-note">
          演示环境说明：支付回调为模拟实现（Mock 收银台）；职位、简历、投递、面试、即时通讯与通知中心均为真实后端接口。
        </p>
      </section>

      <section class="cta-banner">
        <div class="cta-copy">
          <span class="cta-kicker">BOSS AI 直聘</span>
          <h2>{{ store.isRecruiter ? '用 AI 提升招聘效率，快速找到合适人才' : '开启你的下一份好工作' }}</h2>
          <p>
            {{
              store.isRecruiter
                ? '发布职位、搜索人才、安排面试、在线沟通，一站式完成招聘全流程。'
                : '完善在线简历，让招聘者更快看到你；直接开聊，投递进展实时追踪。'
            }}
          </p>
        </div>
        <div class="cta-actions">
          <button type="button" class="cta-primary" @click="ctaPrimary">{{ ctaPrimaryText }}</button>
          <button type="button" class="cta-ghost" @click="router.push('/jobs')">浏览全部职位</button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { jobApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { cities, cityName, degreeText, expText, jobTypeText, salaryText } from '@/utils/job'

const store = useUserStore()
const router = useRouter()

const FALLBACK_KEYWORDS = ['Java开发', '前端开发', '产品经理', '新媒体运营', '销售', '测试工程师']
const FALLBACK_CATEGORIES = [
  { id: '', name: 'Java开发', parentName: '技术研发' },
  { id: '', name: '前端开发', parentName: '技术研发' },
  { id: '', name: '产品经理', parentName: '产品' },
  { id: '', name: 'UI设计师', parentName: '设计' },
  { id: '', name: '新媒体运营', parentName: '运营' },
  { id: '', name: '销售顾问', parentName: '销售' },
  { id: '', name: '测试工程师', parentName: '技术研发' },
  { id: '', name: '数据分析', parentName: '数据' }
]
const TONES = ['teal', 'blue', 'orange', 'purple', 'green', 'amber', 'rose', 'slate']

const keyword = ref('')
const cityCode = ref('')
const hotKeywords = ref<string[]>(FALLBACK_KEYWORDS)
const categories = ref<any[]>([])
const hotJobs = ref<any[]>([])
const totalJobs = ref(0)
const jobsLoading = ref(false)

const categoryCards = computed(() => {
  const out: any[] = []
  for (const group of categories.value || []) {
    const children = (group.children || []).filter((c: any) => c && c.id && c.name)
    const picks = children.length ? children.slice(0, 2) : [group]
    for (const c of picks) {
      if (out.length >= 8 || !c || !c.name) continue
      const name = String(c.name)
      out.push({
        key: `${c.id ?? 'group'}-${out.length}`,
        id: c.id ?? '',
        name,
        parentName: children.length ? String(group.name || '热门方向') : '热门方向',
        glyph: name.slice(0, 1),
        tone: TONES[out.length % TONES.length]
      })
    }
    if (out.length >= 8) break
  }
  if (out.length) return out
  return FALLBACK_CATEGORIES.map((c, i) => ({
    key: `fallback-${i}`,
    ...c,
    glyph: c.name.slice(0, 1),
    tone: TONES[i % TONES.length]
  }))
})

const quickEntries = computed(() => [
  { title: '找职位', desc: '浏览 / 搜索在招职位并收藏', glyph: '职', tone: 'teal', action: () => router.push('/jobs') },
  { title: '我的收藏', desc: '收藏的职位与浏览历史', glyph: '藏', tone: 'orange', action: goFavorites },
  { title: '我的简历', desc: '在线简历、附件与谁看过我', glyph: '简', tone: 'blue', action: goResume },
  { title: '人才搜索', desc: '搜索 / 推荐候选人并查看简历', glyph: '才', tone: 'purple', action: goTalent },
  { title: '招聘者工作台', desc: '发布职位、上下线、刷新与数据', glyph: '招', tone: 'teal', action: goRecruiter },
  { title: '我的求职', desc: '投递进展、面试邀请与改期', glyph: '投', tone: 'green', action: goApplications },
  { title: '候选人管理', desc: '投递候选人、面试安排与收藏', glyph: '选', tone: 'amber', action: goCandidates },
  { title: '消息沟通', desc: '在线聊天、交换联系方式与职位卡片', glyph: '聊', tone: 'blue', action: goMessages },
  { title: '通知中心', desc: '求职进展、面试、审核与系统公告', glyph: '知', tone: 'rose', action: goNotifications },
  { title: '会员与套餐', desc: '求职 VIP / 招聘者套餐、道具与资产', glyph: '会', tone: 'gold', action: goVip },
  { title: '订单与收银台', desc: '订单记录、Mock 支付与资产流水', glyph: '单', tone: 'slate', action: goOrders },
  { title: '职场资讯', desc: '求职指南、行业动态与政策解读', glyph: '讯', tone: 'green', action: () => router.push('/articles') }
])

const ctaPrimaryText = computed(() => {
  if (!store.isLogin) return '立即登录 / 注册'
  return store.isRecruiter ? '进入招聘者工作台' : '继续找好工作'
})

onMounted(() => {
  loadHomeData()
})

async function loadHomeData() {
  jobApi
    .recommendKeywords()
    .then((list) => {
      if (Array.isArray(list) && list.length) hotKeywords.value = list.slice(0, 8)
    })
    .catch(() => {})
  jobApi
    .categories()
    .then((list) => {
      if (Array.isArray(list)) categories.value = list
    })
    .catch(() => {})
  jobsLoading.value = true
  try {
    const res: any = await jobApi.jobs({ pageNum: 1, pageSize: 6 })
    const list = (res && res.list) || []
    hotJobs.value = list.map((job: any) => ({
      ...job,
      benefits: Array.isArray(job.benefits) ? job.benefits : []
    }))
    totalJobs.value = Number(res && res.total) || 0
  } catch {
    hotJobs.value = []
    totalJobs.value = 0
  } finally {
    jobsLoading.value = false
  }
}

function doSearch() {
  const query: any = {}
  const k = keyword.value.trim()
  if (k) query.keyword = k
  if (cityCode.value) query.cityCode = cityCode.value
  router.push({ path: '/jobs', query })
}

function quickSearch(k: string) {
  keyword.value = k
  router.push({ path: '/jobs', query: { keyword: k } })
}

function goCategory(c: any) {
  if (c.id) router.push({ path: '/jobs', query: { categoryId: String(c.id) } })
  else router.push({ path: '/jobs', query: { keyword: c.name } })
}

function goJob(job: any) {
  if (job && job.id) router.push(`/job/${job.id}`)
}

function ctaPrimary() {
  if (!store.isLogin) router.push('/register')
  else if (store.isRecruiter) router.push('/recruiter')
  else router.push('/jobs')
}

function roleLabel(r: string) {
  return r === 'RECRUITER' ? '招聘者' : '求职者'
}
function goFavorites() {
  router.push(store.isLogin ? '/favorites' : '/login')
}
function goResume() {
  router.push(store.isLogin ? '/resume' : '/login')
}
function goTalent() {
  router.push(store.isRecruiter ? '/talent' : store.isLogin ? '/recruiter' : '/login')
}
function goRecruiter() {
  router.push(store.isRecruiter ? '/recruiter/jobs' : store.isLogin ? '/recruiter' : '/login')
}
function goApplications() {
  router.push(store.isLogin ? '/applications' : '/login')
}
function goCandidates() {
  router.push(store.isRecruiter ? '/recruiter/candidates' : store.isLogin ? '/recruiter' : '/login')
}
function goMessages() {
  router.push(store.isLogin ? (store.isRecruiter ? '/recruiter/messages' : '/me/messages') : '/login')
}
function goNotifications() {
  router.push(store.isLogin ? (store.isRecruiter ? '/recruiter/notifications' : '/me/notifications') : '/login')
}
function goVip() {
  router.push(store.isLogin ? (store.isRecruiter ? '/recruiter/assets' : '/me/vip') : '/login')
}
function goOrders() {
  router.push(store.isLogin ? (store.isRecruiter ? '/recruiter/orders' : '/me/orders') : '/login')
}
</script>

<style scoped>
.home-page {
  --brand: #0aa59c;
  --brand-deep: #07857f;
  --brand-ink: #0b3b43;
  --accent: #f08a1d;
  margin: 0 -16px -36px;
  min-height: calc(100vh - 64px);
  background: #f3f8f8;
  color: #173638;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}
.home-page * {
  box-sizing: border-box;
}

.hero {
  position: relative;
  overflow: hidden;
  padding: 52px 0 40px;
  background: linear-gradient(155deg, #062f37 0%, #0a4f56 46%, #0b9a92 100%);
  color: #fff;
}
.hero-grid {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.05) 1px, transparent 1px);
  background-size: 46px 46px;
  -webkit-mask-image: linear-gradient(125deg, #000 0%, transparent 72%);
  mask-image: linear-gradient(125deg, #000 0%, transparent 72%);
  pointer-events: none;
}
.hero-glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.glow-a {
  width: 520px;
  height: 520px;
  top: -220px;
  right: -140px;
  background: radial-gradient(circle, rgba(72, 225, 210, 0.36) 0%, rgba(72, 225, 210, 0) 68%);
}
.glow-b {
  width: 420px;
  height: 420px;
  left: -180px;
  bottom: -220px;
  background: radial-gradient(circle, rgba(255, 183, 77, 0.18) 0%, rgba(255, 183, 77, 0) 70%);
}
.hero-inner {
  position: relative;
  z-index: 1;
  max-width: 1160px;
  margin: 0 auto;
  padding: 0 24px;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  column-gap: 40px;
  align-items: center;
}
.hero-copy {
  min-width: 0;
}
.hero-kicker {
  display: inline-flex;
  align-items: center;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.09);
  color: #9cf0e7;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 1px;
}
.kicker-dot {
  width: 7px;
  height: 7px;
  margin-right: 8px;
  border-radius: 50%;
  background: #5ef0df;
  box-shadow: 0 0 0 4px rgba(94, 240, 223, 0.16);
}
.hero-user {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 20px;
  min-height: 28px;
}
.hello {
  font-size: 15px;
  font-weight: 600;
  color: #fff;
}
.hello.is-guest {
  color: rgba(255, 255, 255, 0.78);
  font-weight: 500;
}
.role-pill {
  display: inline-flex;
  align-items: center;
  padding: 4px 11px;
  border-radius: 999px;
  background: rgba(94, 240, 223, 0.16);
  border: 1px solid rgba(94, 240, 223, 0.35);
  color: #b8faf3;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.3;
}
.hero h1 {
  margin: 12px 0 0;
  font-size: 52px;
  line-height: 1.18;
  font-weight: 800;
  letter-spacing: 2px;
}
.hero h1 em {
  font-style: normal;
  color: #7ff3e7;
}
.hero-sub {
  margin: 14px 0 0;
  max-width: 560px;
  color: rgba(255, 255, 255, 0.76);
  font-size: 15px;
  line-height: 1.75;
}

.search-box {
  display: flex;
  align-items: stretch;
  max-width: 640px;
  margin-top: 26px;
  padding: 8px;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 18px 40px rgba(2, 24, 28, 0.28);
}
.search-field {
  display: flex;
  align-items: center;
  min-width: 0;
}
.keyword-field {
  flex: 1;
  padding: 0 12px 0 14px;
}
.search-icon {
  position: relative;
  width: 16px;
  height: 16px;
  border: 2px solid #8aa3a4;
  border-radius: 50%;
  flex-shrink: 0;
}
.search-icon::after {
  content: '';
  position: absolute;
  right: -5px;
  bottom: -4px;
  width: 7px;
  height: 2px;
  border-radius: 2px;
  background: #8aa3a4;
  transform: rotate(45deg);
}
.keyword-input {
  flex: 1;
  min-width: 0;
  height: 44px;
  margin-left: 10px;
  border: none;
  outline: none;
  background: transparent;
  color: #173638;
  font-size: 14.5px;
  font-family: inherit;
}
.keyword-input::placeholder {
  color: #a3b5b6;
}
.city-field {
  width: 104px;
  padding: 0 8px 0 14px;
  border-left: 1px solid #e5efef;
}
.city-select {
  width: 100%;
  height: 44px;
  border: none;
  outline: none;
  background: transparent;
  color: #28494b;
  font-size: 14px;
  font-family: inherit;
  cursor: pointer;
}
.search-submit {
  flex-shrink: 0;
  height: 44px;
  padding: 0 24px;
  border: none;
  border-radius: 11px;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%);
  color: #fff;
  font-size: 14.5px;
  font-weight: 700;
  letter-spacing: 1px;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(10, 165, 156, 0.28);
  transition: filter 0.2s ease, transform 0.2s ease;
}
.search-submit:hover {
  filter: brightness(1.04);
  transform: translateY(-1px);
}

.hot-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
}
.hot-label {
  margin-right: 2px;
  color: rgba(255, 255, 255, 0.58);
  font-size: 12.5px;
}
.hot-chip {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.9);
  font-size: 12.5px;
  font-family: inherit;
  line-height: 1.4;
  cursor: pointer;
  transition: background 0.2s ease, border-color 0.2s ease;
}
.hot-chip:hover {
  background: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.32);
}

.hero-visual {
  position: relative;
  height: 312px;
}
.visual-card {
  position: absolute;
  right: 0;
  top: 56px;
  width: 336px;
  padding: 20px;
  border-radius: 20px;
  background: #fff;
  color: #173638;
  box-shadow: 0 24px 50px rgba(2, 24, 28, 0.3);
  cursor: pointer;
  transition: transform 0.25s ease;
}
.visual-card:hover {
  transform: translateY(-3px);
}
.vc-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.vc-tag {
  padding: 4px 10px;
  border-radius: 8px;
  background: #e8f9f7;
  color: #078f88;
  font-size: 11.5px;
  font-weight: 700;
}
.vc-live {
  display: inline-flex;
  align-items: center;
  color: #7f9597;
  font-size: 11.5px;
}
.vc-live i {
  width: 6px;
  height: 6px;
  margin-right: 5px;
  border-radius: 50%;
  background: #1fc48f;
  box-shadow: 0 0 0 3px rgba(31, 196, 143, 0.16);
}
.vc-job {
  display: flex;
  align-items: center;
  margin-top: 16px;
}
.vc-logo {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e2f8f5 0%, #c8f1ec 100%);
  color: #078f88;
  font-size: 19px;
  font-weight: 800;
  flex-shrink: 0;
}
.vc-info {
  flex: 1;
  min-width: 0;
  margin-left: 12px;
  display: flex;
  flex-direction: column;
}
.vc-info b {
  font-size: 15.5px;
  font-weight: 700;
  color: #143336;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.vc-info span {
  margin-top: 4px;
  color: #839698;
  font-size: 12px;
}
.vc-job strong {
  margin-left: 10px;
  color: #e88012;
  font-size: 16px;
  font-weight: 800;
  white-space: nowrap;
}
.vc-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 14px;
}
.vc-tags span {
  padding: 4px 9px;
  border-radius: 7px;
  background: #f3f8f8;
  color: #657c7e;
  font-size: 11.5px;
}
.vc-foot {
  display: flex;
  align-items: center;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid #eef4f4;
  color: #819597;
  font-size: 11.5px;
}
.vc-avatar {
  width: 22px;
  height: 22px;
  margin-right: 7px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #0aa59c;
  color: #fff;
  font-size: 9px;
  font-weight: 700;
}
.vc-chat {
  margin-left: auto;
  color: #078f88;
  font-weight: 600;
}
.visual-float {
  position: absolute;
  display: flex;
  align-items: center;
  padding: 11px 14px;
  border-radius: 14px;
  background: #fff;
  color: #173638;
  box-shadow: 0 14px 30px rgba(2, 24, 28, 0.22);
  z-index: 2;
}
.visual-float b {
  display: block;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.3;
}
.visual-float small {
  display: block;
  margin-top: 2px;
  color: #849899;
  font-size: 11px;
  line-height: 1.35;
}
.float-one {
  left: 0;
  bottom: 2px;
}
.vf-icon {
  width: 28px;
  height: 28px;
  margin-right: 9px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #e7f9f1;
  color: #12a56d;
  font-size: 14px;
  font-weight: 800;
}
.float-two {
  top: 0;
  left: 4px;
}
.vf-ai {
  width: 30px;
  height: 30px;
  margin-right: 9px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #35d6c9, #0aa59c);
  color: #fff;
  font-size: 11px;
  font-weight: 800;
}

.hero-stats {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin-top: 34px;
  padding-top: 24px;
  border-top: 1px solid rgba(255, 255, 255, 0.15);
}
.hero-stat {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.hero-stat b {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: 0.5px;
  color: #fff;
}
.hero-stat span {
  color: rgba(255, 255, 255, 0.62);
  font-size: 12.5px;
}

.home-body {
  max-width: 1160px;
  margin: 0 auto;
  padding: 32px 24px 56px;
}
.section {
  margin-bottom: 34px;
}
.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}
.section-head h2 {
  margin: 0;
  font-size: 21px;
  font-weight: 800;
  color: #143336;
  letter-spacing: 0.4px;
}
.section-head p {
  margin: 6px 0 0;
  color: #839698;
  font-size: 13px;
}
.section-side {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}
.section-count {
  color: #93a6a7;
  font-size: 12.5px;
}
.link-more {
  padding: 0;
  border: none;
  background: transparent;
  color: #078f88;
  font-size: 13px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
  white-space: nowrap;
  transition: color 0.2s ease;
}
.link-more:hover {
  color: #0b6f6b;
}

.category-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.category-card {
  display: flex;
  align-items: center;
  padding: 14px 16px;
  border-radius: 14px;
  border: 1px solid #e7f0f0;
  background: #fff;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}
.category-card:hover {
  transform: translateY(-2px);
  border-color: #a9ded9;
  box-shadow: 0 10px 24px rgba(10, 165, 156, 0.1);
}
.cat-icon,
.feature-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-weight: 800;
}
.cat-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  font-size: 17px;
}
.cat-info {
  flex: 1;
  min-width: 0;
  margin-left: 12px;
  display: flex;
  flex-direction: column;
}
.cat-info b {
  color: #173638;
  font-size: 14.5px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cat-info small {
  margin-top: 3px;
  color: #8b9e9f;
  font-size: 12px;
}
.cat-arrow {
  margin-left: 8px;
  color: #b4c4c5;
  font-size: 13px;
  transition: color 0.2s ease, transform 0.2s ease;
}
.category-card:hover .cat-arrow {
  color: #078f88;
  transform: translateX(2px);
}

.tone-teal {
  background: #e4f8f6;
  color: #078f88;
}
.tone-blue {
  background: #e8f2fd;
  color: #2678d6;
}
.tone-orange {
  background: #fff0e2;
  color: #d9780f;
}
.tone-purple {
  background: #f1ecfd;
  color: #7250c9;
}
.tone-green {
  background: #e8f8ee;
  color: #1a9c5c;
}
.tone-amber {
  background: #fff5da;
  color: #c1890e;
}
.tone-rose {
  background: #fdecef;
  color: #cf4d67;
}
.tone-slate {
  background: #edf2f4;
  color: #526b76;
}
.tone-gold {
  background: #fdf2d9;
  color: #b9860c;
}

.jobs-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.job-card {
  display: flex;
  flex-direction: column;
  padding: 18px;
  border-radius: 16px;
  border: 1px solid #e7f0f0;
  background: #fff;
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}
.job-card:hover {
  transform: translateY(-3px);
  border-color: #a9ded9;
  box-shadow: 0 14px 30px rgba(10, 165, 156, 0.12);
}
.job-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.job-main {
  flex: 1;
  min-width: 0;
}
.job-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}
.job-title-row h3 {
  margin: 0;
  color: #143336;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}
.job-flag {
  padding: 2px 6px;
  border-radius: 5px;
  font-size: 10.5px;
  font-weight: 700;
  line-height: 1.4;
  flex-shrink: 0;
}
.job-flag.urgent {
  background: #fff0e2;
  color: #dc7a0e;
}
.job-flag.top {
  background: #e8f8f6;
  color: #078f88;
}
.job-salary {
  margin: 8px 0 0;
  color: #e88012;
  font-size: 17px;
  font-weight: 800;
  letter-spacing: 0.2px;
}
.job-logo {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: linear-gradient(135deg, #f1f8f8, #e3f2f1);
  color: #0a8a83;
  font-size: 18px;
  font-weight: 800;
}
.job-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 12px;
  color: #6f8587;
  font-size: 12.5px;
  line-height: 1.5;
}
.job-meta span {
  padding: 2px 8px;
  border-radius: 6px;
  background: #f4f8f8;
}
.job-company {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  min-width: 0;
}
.job-company b {
  color: #365154;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.job-cat {
  flex-shrink: 0;
  padding: 2px 7px;
  border-radius: 6px;
  background: #e9f8f6;
  color: #0a8f88;
  font-size: 11px;
  font-weight: 600;
}
.job-benefits {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}
.job-benefits span {
  padding: 3px 8px;
  border-radius: 6px;
  border: 1px solid #edf3f3;
  color: #7d9193;
  font-size: 11.5px;
  line-height: 1.4;
}
.job-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 14px;
  border-top: 1px solid #f0f5f5;
  font-size: 12px;
}
.job-hint {
  color: #9aadae;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.job-more {
  flex-shrink: 0;
  color: #078f88;
  font-weight: 600;
}

.skeleton-card {
  min-height: 190px;
  padding: 20px;
  border-radius: 16px;
  border: 1px solid #e7f0f0;
  background: #fff;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.skeleton-line {
  display: block;
  height: 12px;
  border-radius: 6px;
  background: linear-gradient(90deg, #eef5f5 25%, #f7fbfb 50%, #eef5f5 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s ease infinite;
}
.skeleton-line.w60 {
  width: 60%;
  height: 18px;
}
.skeleton-line.w40 {
  width: 40%;
}
.skeleton-line.w80 {
  width: 80%;
}
.skeleton-line.w50 {
  width: 50%;
}
@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

.jobs-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 46px 24px;
  border-radius: 16px;
  border: 1px dashed #cfe4e3;
  background: #fff;
  text-align: center;
}
.empty-mark {
  width: 54px;
  height: 54px;
  margin-bottom: 14px;
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #e8f8f6;
  color: #0a8f88;
  font-size: 22px;
  font-weight: 800;
}
.jobs-empty b {
  color: #284649;
  font-size: 15.5px;
}
.jobs-empty span {
  margin-top: 6px;
  color: #8a9d9e;
  font-size: 13px;
}
.empty-btn {
  margin-top: 16px;
  padding: 9px 22px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #12b5aa 0%, #078f88 100%);
  color: #fff;
  font-size: 13.5px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
}

.feature-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}
.feature-card {
  display: flex;
  align-items: flex-start;
  padding: 17px 16px;
  border-radius: 16px;
  border: 1px solid #e7f0f0;
  background: #fff;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}
.feature-card:hover {
  transform: translateY(-3px);
  border-color: #a9ded9;
  box-shadow: 0 12px 26px rgba(10, 165, 156, 0.1);
}
.feature-icon {
  width: 42px;
  height: 42px;
  border-radius: 13px;
  font-size: 16px;
}
.feature-body {
  flex: 1;
  min-width: 0;
  margin-left: 12px;
  display: flex;
  flex-direction: column;
}
.feature-body b {
  color: #173638;
  font-size: 14.5px;
  font-weight: 700;
  line-height: 1.4;
}
.feature-body small {
  margin-top: 5px;
  color: #84989a;
  font-size: 12px;
  line-height: 1.6;
}
.demo-note {
  margin: 18px 0 0;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid #d9eeec;
  background: #eefaf9;
  color: #62807f;
  font-size: 12px;
  line-height: 1.7;
}

.cta-banner {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 30px 34px;
  border-radius: 22px;
  background: linear-gradient(135deg, #072f37 0%, #0a4f56 50%, #0b9a92 100%);
  color: #fff;
  box-shadow: 0 18px 40px rgba(7, 59, 67, 0.18);
}
.cta-banner::after {
  content: '';
  position: absolute;
  right: -80px;
  top: -110px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(94, 240, 223, 0.28) 0%, rgba(94, 240, 223, 0) 70%);
  pointer-events: none;
}
.cta-copy,
.cta-actions {
  position: relative;
  z-index: 1;
}
.cta-kicker {
  color: #8ff0e6;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 1.6px;
}
.cta-copy h2 {
  margin: 8px 0 0;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: 0.4px;
}
.cta-copy p {
  margin: 8px 0 0;
  max-width: 560px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 13px;
  line-height: 1.7;
}
.cta-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  flex-shrink: 0;
}
.cta-primary,
.cta-ghost {
  height: 42px;
  padding: 0 20px;
  border-radius: 11px;
  font-size: 13.5px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
  transition: transform 0.2s ease, filter 0.2s ease, background 0.2s ease;
}
.cta-primary {
  border: none;
  background: #fff;
  color: #07857f;
  box-shadow: 0 10px 22px rgba(2, 24, 28, 0.22);
}
.cta-primary:hover {
  transform: translateY(-1px);
  filter: brightness(0.98);
}
.cta-ghost {
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}
.cta-ghost:hover {
  background: rgba(255, 255, 255, 0.18);
}

@media (max-width: 1020px) {
  .hero-inner {
    grid-template-columns: 1fr;
  }
  .hero-visual {
    display: none;
  }
  .hero-stats {
    margin-top: 30px;
  }
  .jobs-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .feature-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .category-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 720px) {
  .hero {
    padding: 34px 0 30px;
  }
  .hero-inner {
    padding: 0 16px;
  }
  .hero h1 {
    font-size: 38px;
  }
  .hero-sub {
    font-size: 14px;
  }
  .hero-stats {
    grid-template-columns: repeat(2, 1fr);
    gap: 16px 12px;
  }
  .home-body {
    padding: 24px 16px 40px;
  }
  .section-head {
    align-items: flex-start;
    flex-wrap: wrap;
  }
  .jobs-grid {
    grid-template-columns: 1fr;
  }
  .feature-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .cta-banner {
    flex-direction: column;
    align-items: flex-start;
    padding: 24px;
  }
  .cta-actions {
    width: 100%;
  }
}
@media (max-width: 520px) {
  .search-box {
    flex-wrap: wrap;
    gap: 6px;
  }
  .keyword-field {
    flex: 1 0 100%;
    height: 42px;
  }
  .city-field {
    flex: 1;
    height: 42px;
    border-left: none;
    border-radius: 9px;
    background: #f4f9f9;
    padding: 0 10px;
  }
  .search-submit {
    flex: 1.2;
    height: 42px;
  }
  .section-side .section-count {
    display: none;
  }
}
</style>
