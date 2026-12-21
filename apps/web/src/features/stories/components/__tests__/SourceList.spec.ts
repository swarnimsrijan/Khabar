import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { SourceList, type SourceRef } from '@/features/stories'

const source = (n: number): SourceRef => ({
  articleId: `a${n}`,
  publisher: `Pub ${n}`,
  title: `T${n}`,
  url: `https://news.example.com/${n}`,
  publishedAt: '2026-12-10T10:00:00Z',
})

describe('SourceList', () => {
  it('respects a custom limit', () => {
    const wrapper = mount(SourceList, { props: { sources: [1, 2, 3].map(source), max: 1 } })
    expect(wrapper.findAll('a')).toHaveLength(1)
    expect(wrapper.text()).toContain('+2 more')
  })

  it('opens sources safely in a new tab', () => {
    const wrapper = mount(SourceList, { props: { sources: [source(1)] } })
    const link = wrapper.get('a')
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toBe('noopener noreferrer')
  })
})
