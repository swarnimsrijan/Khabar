import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { FeedView } from '@/features/feed'
import { storyPage as page } from '@/features/stories/testing/stories'
import { jsonResponse } from '@/shared/testing/http'

beforeEach(() => {
  setActivePinia(createPinia())
  vi.unstubAllGlobals()
})

describe('FeedView', () => {
  it('loads the feed and offers more pages', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse(page(['1', '2'], 'c1')))
        .mockResolvedValueOnce(jsonResponse(page(['3'], null))),
    )
    const wrapper = mount(FeedView)
    await flushPromises()
    expect(wrapper.findAll('article')).toHaveLength(2)
    await wrapper.get('.feed__more').trigger('click')
    await flushPromises()
    expect(wrapper.findAll('article')).toHaveLength(3)
    expect(wrapper.find('.feed__more').exists()).toBe(false)
  })

  it('shows an empty state', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(async () => jsonResponse(page([], null))),
    )
    const wrapper = mount(FeedView)
    await flushPromises()
    expect(wrapper.text()).toContain('Nothing here yet')
  })

  it('shows an error with a retry', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse({}, 403))
        .mockResolvedValueOnce(jsonResponse(page(['1'], null))),
    )
    const wrapper = mount(FeedView)
    await flushPromises()
    expect(wrapper.get('[role=alert]').text()).toContain('sign in')
    await wrapper.get('[role=alert] button').trigger('click')
    await flushPromises()
    expect(wrapper.findAll('article')).toHaveLength(1)
  })
})
