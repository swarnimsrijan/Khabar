import { describe, expect, it } from 'vitest'
import { formatDate } from '@/shared/lib/format'

describe('formatDate', () => {
  it('formats an ISO timestamp as a short date', () => {
    expect(formatDate('2026-12-10T09:00:00Z', 'en-GB')).toBe('10 Dec 2026')
  })
})
