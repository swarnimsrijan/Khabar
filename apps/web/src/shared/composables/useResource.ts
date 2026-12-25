import { ref, shallowRef, watch, type Ref, type WatchSource } from 'vue'
import { ApiError } from '@/shared/api'
import type { LoadStatus } from './usePaginatedList'

/**
 * Loads one thing for a reactive key (for example a route id). A new key
 * cancels the request for the old one, so a slow answer never overwrites
 * the page the reader moved on to.
 */
export function useResource<K, T>(
  key: WatchSource<K>,
  fetcher: (key: K, signal: AbortSignal) => Promise<T>,
) {
  const data = shallowRef<T | null>(null) as Ref<T | null>
  const status = ref<LoadStatus>('idle')
  const error = ref<ApiError | null>(null)
  let controller: AbortController | null = null

  async function load(value: K) {
    controller?.abort()
    const current = new AbortController()
    controller = current
    status.value = 'loading'
    error.value = null
    try {
      const result = await fetcher(value, current.signal)
      if (current.signal.aborted) return
      data.value = result
      status.value = 'ready'
    } catch (e) {
      if (current.signal.aborted) return
      data.value = null
      error.value = e instanceof ApiError ? e : new ApiError('Something went wrong.', 0, null)
      status.value = 'error'
    }
  }

  const stop = watch(key, (value) => void load(value), { immediate: true })

  return {
    data,
    status,
    error,
    reload: () => {
      const value = typeof key === 'function' ? (key as () => K)() : (key as Ref<K>).value
      return load(value)
    },
    stop: () => {
      stop()
      controller?.abort()
    },
  }
}
