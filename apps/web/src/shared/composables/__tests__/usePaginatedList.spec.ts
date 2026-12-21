import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { usePaginatedList, type Page } from '@/shared/composables/usePaginatedList'

type Item = { id: string }
const pageOf = (ids: string[], nextCursor: string | null): Page<Item> => ({
  items: ids.map((id) => ({ id })),
  nextCursor,
})

describe('usePaginatedList', () => {
  it('passes the cursor along and stops at the last page', async () => {
    const fetchPage = vi
      .fn<(cursor: string | null) => Promise<Page<Item>>>()
      .mockResolvedValueOnce(pageOf(['a'], 'c1'))
      .mockResolvedValueOnce(pageOf(['b'], null))
    const list = usePaginatedList(fetchPage, (i) => i.id)
    await list.refresh()
    await list.loadMore()
    await list.loadMore()
    expect(fetchPage.mock.calls).toEqual([[null], ['c1']])
    expect(list.items.value.map((i) => i.id)).toEqual(['a', 'b'])
    expect(list.hasMore.value).toBe(false)
  })

  it('shows the API message on failure and a generic one otherwise', async () => {
    const fetchPage = vi
      .fn<(cursor: string | null) => Promise<Page<Item>>>()
      .mockRejectedValueOnce(new ApiError('Not found.', 404, null))
      .mockRejectedValueOnce(new Error('boom'))
    const list = usePaginatedList(fetchPage, (i) => i.id)
    await list.refresh()
    expect(list.error.value).toBe('Not found.')
    await list.refresh()
    expect(list.error.value).toBe('Something went wrong.')
    expect(list.status.value).toBe('error')
  })
})
