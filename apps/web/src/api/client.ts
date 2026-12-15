/**
 * Minimal HTTP client for the Khabar gateway: JSON only, a hard timeout on
 * every call, and errors that carry the request id for support and logs.
 */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly requestId: string | null,
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

export interface RequestOptions {
  signal?: AbortSignal
  timeoutMs?: number
}

const DEFAULT_TIMEOUT_MS = 10_000

export async function getJson<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const timeout = AbortSignal.timeout(options.timeoutMs ?? DEFAULT_TIMEOUT_MS)
  const signal = options.signal ? AbortSignal.any([options.signal, timeout]) : timeout
  let response: Response
  try {
    response = await fetch(path, { headers: { Accept: 'application/json' }, signal })
  } catch (error) {
    if (timeout.aborted) {
      throw new ApiError('The server took too long to respond.', 0, null)
    }
    if (options.signal?.aborted) {
      throw error // cancelled by the caller: let them ignore it
    }
    throw new ApiError('Could not reach the server.', 0, null)
  }
  const requestId = response.headers.get('X-Request-Id')
  if (!response.ok) {
    throw new ApiError(messageFor(response.status), response.status, requestId)
  }
  return (await response.json()) as T
}

function messageFor(status: number): string {
  if (status === 401 || status === 403) return 'You need to sign in to see this.'
  if (status === 404) return 'Not found.'
  if (status >= 500) return 'Something went wrong on our side. Please try again.'
  return `Request failed (${status}).`
}
