import type { StorySummary } from '../types'

export function story(id: string, overrides: Partial<StorySummary> = {}): StorySummary {
  return {
    id,
    headline: `Headline ${id}`,
    summary: `Summary ${id}`,
    kind: 'fact',
    topics: ['AI infrastructure'],
    eventAt: '2026-12-10T09:00:00Z',
    updatedAt: '2026-12-11T09:00:00Z',
    sources: [
      {
        articleId: `a-${id}`,
        publisher: 'Example Times',
        title: 'Original report',
        url: 'https://news.example.com/a',
        publishedAt: '2026-12-10T10:00:00Z',
      },
    ],
    ...overrides,
  }
}

export function storyPage(ids: string[], nextCursor: string | null) {
  return { items: ids.map((id) => story(id)), nextCursor }
}
