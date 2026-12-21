import { computed, ref, type Ref } from 'vue'
import { ApiError } from '@/shared/api'

export type LoadStatus = 'idle' | 'loading' | 'ready' | 'error'

export interface Page<T> {
  items: T[]
  nextCursor: string | null
}

/**
 * Cursor paging for any list. Only one request is in flight at a time
 * (repeated calls share it), an item that shows up on two pages is kept
 * once, and a failed page keeps what was already loaded.
 */
export function usePaginatedList<T>(
  fetchPage: (cursor: string | null) => Promise<Page<T>>,
  keyOf: (item: T) => string,
) {
  const items = ref([]) as Ref<T[]>
  const nextCursor = ref<string | null>(null)
  const status = ref<LoadStatus>('idle')
  const error = ref<string | null>(null)
  const loadedOnce = ref(false)
  let inFlight: Promise<void> | null = null

  const hasMore = computed(() => !loadedOnce.value || nextCursor.value !== null)

  function load(reset: boolean): Promise<void> {
    if (inFlight) return inFlight
    if (!reset && !hasMore.value) return Promise.resolve()
    status.value = 'loading'
    error.value = null
    inFlight = (async () => {
      try {
        const page = await fetchPage(reset ? null : nextCursor.value)
        const base = reset ? [] : items.value
        const seen = new Set(base.map(keyOf))
        const fresh = page.items.filter((item) => {
          const key = keyOf(item)
          if (seen.has(key)) return false
          seen.add(key)
          return true
        })
        items.value = [...base, ...fresh]
        nextCursor.value = page.nextCursor
        loadedOnce.value = true
        status.value = 'ready'
      } catch (e) {
        error.value = e instanceof ApiError ? e.message : 'Something went wrong.'
        status.value = 'error'
      } finally {
        inFlight = null
      }
    })()
    return inFlight
  }

  return {
    items,
    status,
    error,
    hasMore,
    refresh: () => load(true),
    loadMore: () => load(false),
  }
}
