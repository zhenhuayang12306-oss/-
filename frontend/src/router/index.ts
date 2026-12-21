import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

export function defaultHomeForAuth(auth: ReturnType<typeof useAuthStore>) {
  if (auth.isAdmin) return '/admin/dashboard'
  if (auth.isGridWorker) return '/admin/grid-workbench'
  return '/m/home'
}

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/', name: 'Portal', component: () => import('@/views/portal/PortalView.vue') },
    { path: '/portal', redirect: '/' },
    { path: '/login', name: 'Login', component: () => import('@/views/auth/LoginView.vue') },
    {
      path: '/admin/dashboard',
      name: 'DashboardScreen',
      component: () => import('@/views/admin/DashboardScreen.vue'),
      meta: { requiresAuth: true, adminOnly: true, strictAdmin: true }
    },
    {
      path: '/admin',
      component: () => import('@/layouts/AdminLayout.vue'),
      meta: { requiresAuth: true, adminOnly: true },
      redirect: '/admin/elders',
      children: [
        {
          path: 'grid-workbench',
          name: 'GridWorkbench',
          component: () => import('@/views/admin/GridWorkbenchView.vue'),
          meta: { gridWorkerOnly: true }
        },
        { path: 'elders', name: 'AdminElders', component: () => import('@/views/admin/ElderManageView.vue') },
        { path: 'orders', name: 'AdminOrders', component: () => import('@/views/admin/OrderDispatchView.vue') },
        { path: 'reviews', name: 'AdminReviews', component: () => import('@/views/admin/AnomalyReviewView.vue') },
        { path: 'timebank', name: 'AdminTimeBank', component: () => import('@/views/admin/TimeBankAdminView.vue') },
        {
          path: 'system',
          name: 'AdminSystem',
          component: () => import('@/views/admin/SystemConfigView.vue'),
          meta: { strictAdmin: true }
        }
      ]
    },
    {
      path: '/m',
      component: () => import('@/layouts/MobileLayout.vue'),
      meta: { requiresAuth: true },
      redirect: '/m/home',
      children: [
        { path: 'home', name: 'MobileHome', component: () => import('@/views/mobile/MobileHomeView.vue') },
        { path: 'pool', name: 'MobilePool', component: () => import('@/views/mobile/VolunteerPoolView.vue') },
        { path: 'orders', name: 'MobileOrders', component: () => import('@/views/mobile/MobileOrdersView.vue') },
        { path: 'timebank', name: 'MobileTimeBank', component: () => import('@/views/mobile/MobileTimeBankView.vue') },
        { path: 'profile', name: 'MobileProfile', component: () => import('@/views/mobile/MobileProfileView.vue') }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.path === '/login') {
    if (auth.isLoggedIn) {
      return defaultHomeForAuth(auth)
    }
    return true
  }
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return '/login'
  }
  if (to.meta.strictAdmin && !auth.isAdmin) {
    return auth.isGridWorker ? '/admin/grid-workbench' : '/m/home'
  }
  if (to.meta.gridWorkerOnly && !auth.isGridWorker) {
    return auth.isAdmin ? '/admin/dashboard' : '/m/home'
  }
  if (to.meta.adminOnly && !auth.canAccessAdmin) {
    return '/m/home'
  }
  return true
})

export default router
