import { getJson, type RequestOptions } from '@/shared/api'
import type { Page } from '@/shared/composables/usePaginatedList'
import type { StorySummary } from '@/features/stories'

export const FEED_PAGE_SIZE = 20

/** One page of the personalized feed, cursor-paginated. */
export type FeedPage = Page<StorySummary>

export function fetchFeed(cursor: string | null, options: RequestOptions = {}): Promise<FeedPage> {
  const params = new URLSearchParams({ limit: String(FEED_PAGE_SIZE) })
  if (cursor) params.set('cursor', cursor)
  return getJson<FeedPage>(`/v1/feed?${params}`, options)
}
