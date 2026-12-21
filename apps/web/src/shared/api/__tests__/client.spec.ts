import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, getJson } from '@/shared/api'
import { jsonResponse } from '@/shared/testing/http'

afterEach(() => vi.unstubAllGlobals())

describe('getJson', () => {
  it('returns parsed JSON', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({ ok: true })))
    await expect(getJson('/v1/x')).resolves.toEqual({ ok: true })
  })

  it('maps HTTP errors and keeps the request id', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({}, 503, 'req-abcdef12')),
    )
    const error = (await getJson('/v1/x').catch((e: unknown) => e)) as ApiError
    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(503)
    expect(error.requestId).toBe('req-abcdef12')
    expect(error.message).toMatch(/our side/)
  })

  it('asks the user to sign in on 401/403', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({}, 403)))
    await expect(getJson('/v1/x')).rejects.toThrow(/sign in/)
  })

  it('times out instead of hanging', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>((_url, init) => {
        return new Promise((_resolve, reject) => {
          init?.signal?.addEventListener('abort', () =>
            reject(new DOMException('aborted', 'AbortError')),
          )
        })
      }),
    )
    await expect(getJson('/v1/slow', { timeoutMs: 20 })).rejects.toThrow(/too long/)
  })

  it('reports network failures plainly', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn<typeof fetch>().mockRejectedValue(new TypeError('Failed to fetch')),
    )
    await expect(getJson('/v1/x')).rejects.toThrow(/Could not reach/)
  })
})
