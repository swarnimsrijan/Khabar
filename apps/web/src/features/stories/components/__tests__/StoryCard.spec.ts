import { describe, expect, it } from 'vitest'
import { mount, RouterLinkStub } from '@vue/test-utils'
import { StoryCard } from '@/features/stories'
import { story } from '@/features/stories/testing/stories'

describe('StoryCard', () => {
  it('labels reported facts, analysis and forecasts differently', () => {
    const labels = (['fact', 'analysis', 'forecast'] as const).map((kind) =>
      mount(StoryCard, { props: { story: story('1', { kind }) } })
        .get('[data-kind]')
        .text(),
    )
    expect(labels).toEqual(['Reported', 'Analysis', 'Possible outcome'])
  })

  it('links sources safely and summarises extra ones', () => {
    const sources = ['A', 'B', 'C', 'D', 'E'].map((p, i) => ({
      articleId: `a${i}`,
      publisher: p,
      title: 't',
      url: `https://news.example.com/${i}`,
      publishedAt: '2026-12-10T10:00:00Z',
    }))
    const wrapper = mount(StoryCard, { props: { story: story('1', { sources }) } })
    const links = wrapper.findAll('footer a')
    expect(links.map((a) => a.text())).toEqual(['A', 'B', 'C'])
    for (const a of links) {
      expect(a.attributes('rel')).toBe('noopener noreferrer')
      expect(a.attributes('target')).toBe('_blank')
    }
    expect(wrapper.text()).toContain('+2 more')
  })

  it('flags a story without sources', () => {
    const wrapper = mount(StoryCard, { props: { story: story('1', { sources: [] }) } })
    expect(wrapper.text()).toContain('none yet')
  })

  it('shows event time separately from update time', () => {
    const wrapper = mount(StoryCard, { props: { story: story('1') } })
    const times = wrapper.findAll('time').map((t) => t.attributes('datetime'))
    expect(times).toEqual(['2026-12-10T09:00:00Z', '2026-12-11T09:00:00Z'])
  })

  it('links the headline to the story page', () => {
    const wrapper = mount(StoryCard, { props: { story: story('article-3') } })
    expect(wrapper.get('h2').findComponent(RouterLinkStub).props('to')).toEqual({
      name: 'story',
      params: { id: 'article-3' },
    })
  })
})
