import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchFeed } from '@/features/feed'
import { storyPage } from '@/features/stories/testing/stories'
import { jsonResponse } from '@/shared/testing/http'

afterEach(() => vi.unstubAllGlobals())

describe('fetchFeed', () => {
  it('sends the page size and cursor', async () => {
    const fetchMock = vi.fn<typeof fetch>(async () => jsonResponse(storyPage(['1'], null)))
    vi.stubGlobal('fetch', fetchMock)
    await fetchFeed('abc==')
    expect(fetchMock.mock.calls[0]![0]).toBe('/v1/feed?limit=20&cursor=abc%3D%3D')
    await fetchFeed(null)
    expect(fetchMock.mock.calls[1]![0]).toBe('/v1/feed?limit=20')
  })
})
