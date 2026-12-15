import { createRouter, createWebHistory } from 'vue-router'
import FeedView from '../views/FeedView.vue'

export const routes = [
  { path: '/', name: 'feed', component: FeedView },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFoundView.vue'),
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

export default router
