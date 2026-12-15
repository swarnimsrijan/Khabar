import type { FeedPage, StorySummary } from '@/api/types'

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

export function page(ids: string[], nextCursor: string | null): FeedPage {
  return { items: ids.map((id) => story(id)), nextCursor }
}

export function jsonResponse(body: unknown, status = 200, requestId = 'req-1234567890'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json', 'X-Request-Id': requestId },
  })
}
