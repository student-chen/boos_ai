import { createRouter, createWebHistory } from 'vue-router'
import { useAdminStore } from '@/stores/admin'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('@/views/Login.vue'), meta: { public: true } },
    {
      path: '/',
      component: () => import('@/layouts/AdminLayout.vue'),
      children: [
        { path: '', redirect: '/dashboard' },
        { path: 'dashboard', component: () => import('@/views/Dashboard.vue') },
        { path: 'page/:menuId', component: () => import('@/views/DynamicPage.vue') }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
  ]
})

router.beforeEach(async (to) => {
  const store = useAdminStore()
  if (to.meta.public) return true
  if (!store.token) return { path: '/login' }
  if (!store.menus || store.menus.length === 0) {
    try {
      await store.fetchMe()
    } catch {
      await store.logout()
      return { path: '/login' }
    }
  }
  return true
})

export default router
