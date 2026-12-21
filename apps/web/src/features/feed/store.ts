import { defineStore } from 'pinia'
import { usePaginatedList } from '@/shared/composables/usePaginatedList'
import { fetchFeed } from './api'

export type { LoadStatus as FeedStatus } from '@/shared/composables/usePaginatedList'

/** The personalized feed: cursor pages of stories, kept across route changes. */
export const useFeedStore = defineStore('feed', () => {
  const { items, status, error, hasMore, refresh, loadMore } = usePaginatedList(
    (cursor) => fetchFeed(cursor),
    (story) => story.id,
  )
  return { stories: items, status, error, hasMore, refresh, loadMore }
})
