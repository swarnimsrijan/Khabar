<script setup lang="ts">
import { formatDate } from '@/shared/lib/format'
import type { StorySummary } from '../types'
import ClaimBadge from './ClaimBadge.vue'

defineProps<{ story: Pick<StorySummary, 'kind' | 'eventAt' | 'updatedAt'> }>()
</script>

<template>
  <div class="meta">
    <ClaimBadge :kind="story.kind" />
    <time v-if="story.eventAt" :datetime="story.eventAt" class="muted">
      Happened {{ formatDate(story.eventAt) }}
    </time>
    <time :datetime="story.updatedAt" class="muted">Updated {{ formatDate(story.updatedAt) }}</time>
  </div>
</template>

<style scoped>
.meta {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  flex-wrap: wrap;
}
.muted {
  color: var(--muted);
  font-size: 0.85rem;
}
</style>
