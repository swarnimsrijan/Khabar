<script setup lang="ts">
import { ChipList } from '@/shared/ui'
import type { StorySummary } from '../types'
import SourceList from './SourceList.vue'
import StoryMeta from './StoryMeta.vue'

defineProps<{ story: StorySummary }>()
</script>

<template>
  <article class="card">
    <header><StoryMeta :story="story" /></header>
    <h2 class="card__headline">
      <RouterLink :to="{ name: 'story', params: { id: story.id } }">{{
        story.headline
      }}</RouterLink>
    </h2>
    <p class="card__summary">{{ story.summary }}</p>
    <ChipList :items="story.topics" label="Topics" />
    <footer><SourceList :sources="story.sources" /></footer>
  </article>
</template>

<style scoped>
.card {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.25rem;
  background: var(--surface);
}
.card__headline {
  margin: 0.5rem 0 0.25rem;
  font-size: 1.2rem;
}
.card__headline a {
  color: inherit;
  text-decoration: none;
}
.card__headline a:hover,
.card__headline a:focus-visible {
  text-decoration: underline;
}
.card__summary {
  margin: 0 0 0.5rem;
}
</style>
