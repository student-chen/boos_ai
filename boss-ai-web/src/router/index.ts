import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('@/views/Login.vue'), meta: { public: true } },
    { path: '/register', component: () => import('@/views/Login.vue'), meta: { public: true } },
    { path: '/agreement', component: () => import('@/views/Agreement.vue'), meta: { public: true, doc: 'agreement' } },
    { path: '/privacy', component: () => import('@/views/Agreement.vue'), meta: { public: true, doc: 'privacy' } },
    {
      path: '/',
      component: () => import('@/layouts/BasicLayout.vue'),
      children: [
        { path: '', redirect: '/home' },
        { path: 'home', component: () => import('@/views/Home.vue'), meta: { public: true } },
        { path: 'jobs', component: () => import('@/views/Jobs.vue'), meta: { public: true } },
        { path: 'job/:id', component: () => import('@/views/JobDetail.vue'), meta: { public: true } },
        { path: 'companies/:id', component: () => import('@/views/CompanyDetail.vue'), meta: { public: true } },
        { path: 'articles', component: () => import('@/views/Articles.vue'), meta: { public: true } },
        { path: 'articles/:id', component: () => import('@/views/ArticleDetail.vue'), meta: { public: true } },
        { path: 'help', component: () => import('@/views/Help.vue'), meta: { public: true } },
        { path: 'favorites', alias: '/me/favorites', component: () => import('@/views/Favorites.vue') },
        { path: 'profile', alias: '/me/profile', component: () => import('@/views/Profile.vue') },
        { path: 'resume', alias: '/me/resume', component: () => import('@/views/Resume.vue') },
        { path: 'talent', component: () => import('@/views/Talent.vue'), meta: { recruiter: true } },
        { path: 'applications', alias: '/me/applications', component: () => import('@/views/MyApplications.vue') },
        { path: 'me/messages', component: () => import('@/views/Messages.vue') },
        { path: 'me/notifications', component: () => import('@/views/Notifications.vue') },
        { path: 'me/interviews', component: () => import('@/views/Interviews.vue') },
        { path: 'me/history', component: () => import('@/views/History.vue') },
        { path: 'me/attachments', component: () => import('@/views/Attachments.vue') },
        { path: 'me/settings', component: () => import('@/views/Settings.vue') },
        { path: 'me/feedback', component: () => import('@/views/Feedback.vue') },
        { path: 'me/vip', component: () => import('@/views/Vip.vue') },
        { path: 'me/orders', component: () => import('@/views/Orders.vue') },
        { path: 'pay/mock', component: () => import('@/views/MockCashier.vue') },
        { path: 'recruiter', component: () => import('@/views/Recruiter.vue'), meta: { recruiter: true } },
        { path: 'recruiter/onboarding', component: () => import('@/views/RecruiterOnboarding.vue') },
        { path: 'recruiter/messages', component: () => import('@/views/Messages.vue'), meta: { recruiter: true } },
        { path: 'recruiter/notifications', component: () => import('@/views/Notifications.vue'), meta: { recruiter: true } },
        { path: 'recruiter/jobs', component: () => import('@/views/RecruiterJobs.vue'), meta: { recruiter: true } },
        { path: 'recruiter/jobs/new', component: () => import('@/views/RecruiterJobEdit.vue'), meta: { recruiter: true } },
        { path: 'recruiter/jobs/:id/edit', component: () => import('@/views/RecruiterJobEdit.vue'), meta: { recruiter: true } },
        { path: 'recruiter/jobs/:id', component: () => import('@/views/RecruiterJobDetail.vue'), meta: { recruiter: true } },
        { path: 'recruiter/candidates', component: () => import('@/views/RecruiterCandidates.vue'), meta: { recruiter: true } },
        { path: 'recruiter/company', component: () => import('@/views/RecruiterCompany.vue'), meta: { recruiter: true } },
        { path: 'recruiter/team', component: () => import('@/views/RecruiterTeam.vue'), meta: { recruiter: true } },
        { path: 'recruiter/analytics', component: () => import('@/views/RecruiterAnalytics.vue'), meta: { recruiter: true } },
        { path: 'recruiter/settings', component: () => import('@/views/RecruiterSettings.vue'), meta: { recruiter: true } },
        { path: 'recruiter/assets', component: () => import('@/views/RecruiterAssets.vue'), meta: { recruiter: true } },
        { path: 'recruiter/orders', component: () => import('@/views/Orders.vue'), meta: { recruiter: true } },
        { path: 'recruiter/talent', redirect: '/talent' },
        { path: 'recruiter/talent/recommend', redirect: { path: '/talent', query: { tab: 'recommend' } } },
        { path: 'recruiter/interviews', redirect: { path: '/recruiter/candidates', query: { tab: 'interviews' } } },
        { path: 'recruiter/candidates/favorites', redirect: { path: '/recruiter/candidates', query: { tab: 'favorites' } } },
        { path: '403', component: () => import('@/views/Error.vue'), meta: { public: true, code: '403' } },
        { path: '404', component: () => import('@/views/Error.vue'), meta: { public: true, code: '404' } },
        { path: ':pathMatch(.*)*', component: () => import('@/views/Error.vue'), meta: { public: true, code: '404' } }
      ]
    }
  ]
})

router.beforeEach(async (to) => {
  const store = useUserStore()
  if (store.token && !store.loaded) {
    try {
      await store.fetchMe()
    } catch {
      /* token 失效由 request 层清理 */
    }
  }
  if (to.meta.public) return true
  if (!store.token) return { path: '/login', query: { redirect: to.fullPath } }
  if (to.meta.recruiter && !store.isRecruiter) {
    return { path: to.path.startsWith('/recruiter') ? '/recruiter/onboarding' : '/403' }
  }
  if (to.path.startsWith('/recruiter')) {
    const exempt = ['/recruiter/onboarding', '/recruiter/settings', '/recruiter/notifications', '/recruiter/messages']
    if (!exempt.includes(to.path) && store.me?.recruiter && !store.me.recruiter.companyId) {
      return { path: '/recruiter/onboarding' }
    }
  }
  return true
})

export default router
