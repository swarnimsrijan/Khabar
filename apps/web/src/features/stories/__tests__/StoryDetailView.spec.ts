import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { fetchStory, StoryDetailView } from '@/features/stories'
import { storyDetail } from '@/features/stories/testing/stories'
import { jsonResponse } from '@/shared/testing/http'

afterEach(() => vi.unstubAllGlobals())

describe('fetchStory', () => {
  it('escapes the id in the path', async () => {
    const fetchMock = vi.fn<typeof fetch>(async () => jsonResponse(storyDetail('1')))
    vi.stubGlobal('fetch', fetchMock)
    await fetchStory('article-1/../x')
    expect(fetchMock.mock.calls[0]![0]).toBe('/v1/stories/article-1%2F..%2Fx')
  })
})

describe('StoryDetailView', () => {
  it('shows the claims with their sources, all sources and related coverage', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(async () => jsonResponse(storyDetail('article-7'))),
    )
    const wrapper = mount(StoryDetailView, { props: { id: 'article-7' } })
    await flushPromises()
    expect(wrapper.get('h1').text()).toBe('Headline article-7')
    expect(wrapper.get('.claim').text()).toContain('Claim article-7')
    expect(wrapper.get('.claim [data-kind]').attributes('data-kind')).toBe('fact')
    expect(wrapper.get('.claim a').attributes('href')).toBe('https://news.example.com/a')
    expect(wrapper.get('.sources a').attributes('rel')).toBe('noopener noreferrer')
    const links = wrapper.findAllComponents(RouterLinkStub).map((l) => l.props('to'))
    expect(links).toContainEqual({ name: 'story', params: { id: 'article-7-r' } })
  })

  it('says when a story does not exist, without a retry', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>(async () => jsonResponse({}, 404)),
    )
    const wrapper = mount(StoryDetailView, { props: { id: 'article-404' } })
    await flushPromises()
    expect(wrapper.get('h1').text()).toBe('Story not found')
    expect(wrapper.find('[role=alert] button').exists()).toBe(false)
  })

  it('offers a retry on other errors', async () => {
    vi.stubGlobal(
      'fetch',
      vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(jsonResponse({}, 503))
        .mockResolvedValueOnce(jsonResponse(storyDetail('article-1'))),
    )
    const wrapper = mount(StoryDetailView, { props: { id: 'article-1' } })
    await flushPromises()
    expect(wrapper.get('[role=alert]').text()).toContain('our side')
    await wrapper.get('[role=alert] button').trigger('click')
    await flushPromises()
    expect(wrapper.get('h1').text()).toBe('Headline article-1')
  })
})
