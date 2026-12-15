<script setup lang="ts">
import { computed } from 'vue'
import type { StorySummary } from '@/api/types'
import ClaimBadge from './ClaimBadge.vue'

const props = defineProps<{ story: StorySummary }>()

const MAX_SOURCES = 3

const shownSources = computed(() => props.story.sources.slice(0, MAX_SOURCES))
const moreSources = computed(() => Math.max(0, props.story.sources.length - MAX_SOURCES))

function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString(undefined, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
}
</script>

<template>
  <article class="card">
    <header class="card__header">
      <ClaimBadge :kind="story.kind" />
      <time v-if="story.eventAt" :datetime="story.eventAt" class="muted">
        Happened {{ formatDate(story.eventAt) }}
      </time>
      <time :datetime="story.updatedAt" class="muted"
        >Updated {{ formatDate(story.updatedAt) }}</time
      >
    </header>
    <h2 class="card__headline">{{ story.headline }}</h2>
    <p class="card__summary">{{ story.summary }}</p>
    <ul v-if="story.topics.length" class="card__topics" aria-label="Topics">
      <li v-for="topic in story.topics" :key="topic">{{ topic }}</li>
    </ul>
    <footer class="card__sources">
      <span class="muted">Sources:</span>
      <template v-if="story.sources.length">
        <a
          v-for="source in shownSources"
          :key="source.articleId"
          :href="source.url"
          target="_blank"
          rel="noopener noreferrer"
          >{{ source.publisher }}</a
        >
        <span v-if="moreSources" class="muted">+{{ moreSources }} more</span>
      </template>
      <span v-else class="warning">none yet</span>
    </footer>
  </article>
</template>

<style scoped>
.card {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.25rem;
  background: var(--surface);
}
.card__header {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  flex-wrap: wrap;
}
.card__headline {
  margin: 0.5rem 0 0.25rem;
  font-size: 1.2rem;
}
.card__summary {
  margin: 0 0 0.5rem;
}
.card__topics {
  display: flex;
  gap: 0.5rem;
  list-style: none;
  padding: 0;
  margin: 0 0 0.5rem;
  font-size: 0.8rem;
}
.card__topics li {
  background: var(--chip);
  padding: 0.1rem 0.5rem;
  border-radius: 6px;
}
.card__sources {
  display: flex;
  gap: 0.6rem;
  flex-wrap: wrap;
  font-size: 0.85rem;
}
.muted {
  color: var(--muted);
  font-size: 0.85rem;
}
.warning {
  color: var(--forecast);
}
</style>
