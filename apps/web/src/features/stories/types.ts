/** Where a statement came from. Every story and claim links back to its sources. */
export interface SourceRef {
  articleId: string
  publisher: string
  title: string
  url: string
  publishedAt: string // ISO-8601
}

/** Reported fact, the system's analysis, or a forecast. Always shown to the reader. */
export type ClaimKind = 'fact' | 'analysis' | 'forecast'

export interface StorySummary {
  id: string
  headline: string
  summary: string
  kind: ClaimKind
  topics: string[]
  /** When the event happened, which can differ from when it was published. */
  eventAt: string | null
  updatedAt: string
  sources: SourceRef[]
}

/** A statement in a story and the sources (article ids) that support it. */
export interface Claim {
  text: string
  kind: ClaimKind
  sourceIds: string[]
}

/** Everything the story page shows. */
export interface StoryDetail extends StorySummary {
  language: string | null
  claims: Claim[]
  /** Other coverage of the same event. */
  related: StorySummary[]
}
