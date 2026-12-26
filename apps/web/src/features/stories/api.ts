import { getJson, type RequestOptions } from '@/shared/api'
import type { StoryDetail } from './types'

export function fetchStory(id: string, options: RequestOptions = {}): Promise<StoryDetail> {
  return getJson<StoryDetail>(`/v1/stories/${encodeURIComponent(id)}`, options)
}
