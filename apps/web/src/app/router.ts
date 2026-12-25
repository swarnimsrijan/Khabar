import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { FeedView } from '@/features/feed'
import { StoryDetailView } from '@/features/stories'

/**
 * Each feature owns its pages; the router only maps paths to them.
 * The feed is the landing page, so it is loaded eagerly.
 */
export const routes: RouteRecordRaw[] = [
  { path: '/', name: 'feed', component: FeedView },
  { path: '/stories/:id', name: 'story', component: StoryDetailView, props: true },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('./NotFoundView.vue'),
  },
]

export default createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: (_to, _from, saved) => saved ?? { top: 0 },
})
