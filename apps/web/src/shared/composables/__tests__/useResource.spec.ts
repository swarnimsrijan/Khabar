import { describe, expect, it, vi } from 'vitest'
import { nextTick, ref } from 'vue'
import { ApiError } from '@/shared/api'
import { useResource } from '@/shared/composables/useResource'

describe('useResource', () => {
  it('loads for the key and ignores answers for a key the reader left', async () => {
    const resolvers = new Map<string, (v: string) => void>()
    const fetcher = vi.fn<(key: string, signal: AbortSignal) => Promise<string>>(
      (key) => new Promise<string>((resolve) => resolvers.set(key, resolve)),
    )
    const id = ref('a')
    const res = useResource(id, fetcher)
    expect(res.status.value).toBe('loading')
    id.value = 'b'
    await nextTick()
    resolvers.get('a')!('A')
    resolvers.get('b')!('B')
    await vi.waitFor(() => expect(res.status.value).toBe('ready'))
    expect(res.data.value).toBe('B')
    const signal = fetcher.mock.calls[0]![1]
    expect(signal.aborted).toBe(true)
  })

  it('keeps the API error so pages can tell "not found" apart', async () => {
    const res = useResource(ref('x'), async () => {
      throw new ApiError('Not found.', 404, 'req-1')
    })
    await vi.waitFor(() => expect(res.status.value).toBe('error'))
    expect(res.error.value?.status).toBe(404)
    expect(res.data.value).toBeNull()
  })
})
