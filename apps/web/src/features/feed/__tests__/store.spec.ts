import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useFeedStore } from '@/features/feed'
import { storyPage as page } from '@/features/stories/testing/stories'
import { jsonResponse } from '@/shared/testing/http'

beforeEach(() => {
  setActivePinia(createPinia())
  vi.unstubAllGlobals()
})

describe('feed store', () => {
  it('appends pages by cursor and stops at the end', async () => {
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(jsonResponse(page(['1', '2'], 'c1')))
      .mockResolvedValueOnce(jsonResponse(page(['3'], null)))
    vi.stubGlobal('fetch', fetchMock)
    const feed = useFeedStore()
    await feed.refresh()
    await feed.loadMore()
    expect(feed.stories.map((s) => s.id)).toEqual(['1', '2', '3'])
    expect(feed.hasMore).toBe(false)
    await feed.loadMore()
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('keeps a story once when it appears on two pages', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse(page(['1', '2'], 'c1')))
        .mockResolvedValueOnce(jsonResponse(page(['2', '3', '3'], null))),
    )
    const feed = useFeedStore()
    await feed.refresh()
    await feed.loadMore()
    expect(feed.stories.map((s) => s.id)).toEqual(['1', '2', '3'])
  })

  it('shares one request between concurrent loads', async () => {
    let resolve!: (r: Response) => void
    const fetchMock = vi.fn<typeof fetch>(() => new Promise<Response>((r) => (resolve = r)))
    vi.stubGlobal('fetch', fetchMock)
    const feed = useFeedStore()
    const a = feed.refresh()
    const b = feed.loadMore()
    const c = feed.refresh()
    resolve(jsonResponse(page(['1'], null)))
    await Promise.all([a, b, c])
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(feed.stories).toHaveLength(1)
  })

  it('keeps loaded stories and reports the error when a page fails', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse(page(['1'], 'c1')))
        .mockResolvedValueOnce(jsonResponse({}, 500)),
    )
    const feed = useFeedStore()
    await feed.refresh()
    await feed.loadMore()
    expect(feed.status).toBe('error')
    expect(feed.error).toMatch(/our side/)
    expect(feed.stories.map((s) => s.id)).toEqual(['1'])
  })

  it('refresh replaces the list', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse(page(['1'], 'c1')))
        .mockResolvedValueOnce(jsonResponse(page(['9'], null))),
    )
    const feed = useFeedStore()
    await feed.refresh()
    await feed.refresh()
    expect(feed.stories.map((s) => s.id)).toEqual(['9'])
  })
})
