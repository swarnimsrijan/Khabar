import { getJson, type RequestOptions } from './client'
import type { FeedPage } from './types'

export const FEED_PAGE_SIZE = 20

export function fetchFeed(cursor: string | null, options: RequestOptions = {}): Promise<FeedPage> {
  const params = new URLSearchParams({ limit: String(FEED_PAGE_SIZE) })
  if (cursor) params.set('cursor', cursor)
  return getJson<FeedPage>(`/v1/feed?${params}`, options)
}
