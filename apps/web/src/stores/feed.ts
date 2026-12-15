import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { ApiError } from '@/api/client'
import { fetchFeed } from '@/api/feed'
import type { StorySummary } from '@/api/types'

export type FeedStatus = 'idle' | 'loading' | 'ready' | 'error'

/**
 * The personalized feed. Pages are appended by cursor; only one request is
 * in flight at a time (repeated "load more" clicks share it), and a story
 * that shows up on two pages is kept once.
 */
export const useFeedStore = defineStore('feed', () => {
  const stories = ref<StorySummary[]>([])
  const nextCursor = ref<string | null>(null)
  const status = ref<FeedStatus>('idle')
  const error = ref<string | null>(null)
  const loadedOnce = ref(false)
  let inFlight: Promise<void> | null = null

  const hasMore = computed(() => !loadedOnce.value || nextCursor.value !== null)

  function load(reset: boolean): Promise<void> {
    if (inFlight) return inFlight
    if (!reset && !hasMore.value) return Promise.resolve()
    status.value = 'loading'
    error.value = null
    inFlight = (async () => {
      try {
        const page = await fetchFeed(reset ? null : nextCursor.value)
        const base = reset ? [] : stories.value
        const seen = new Set(base.map((s) => s.id))
        stories.value = [...base, ...page.items.filter((s) => !seen.has(s.id) && seen.add(s.id))]
        nextCursor.value = page.nextCursor
        loadedOnce.value = true
        status.value = 'ready'
      } catch (e) {
        error.value = e instanceof ApiError ? e.message : 'Something went wrong.'
        status.value = 'error'
      } finally {
        inFlight = null
      }
    })()
    return inFlight
  }

  return {
    stories,
    status,
    error,
    hasMore,
    refresh: () => load(true),
    loadMore: () => load(false),
  }
})
