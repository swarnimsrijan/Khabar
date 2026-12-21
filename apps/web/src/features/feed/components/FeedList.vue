<script setup lang="ts">
import { StoryCard, type StorySummary } from '@/features/stories'

defineProps<{ stories: StorySummary[] }>()
</script>

<template>
  <ol class="feed-list">
    <li v-for="story in stories" :key="story.id"><StoryCard :story="story" /></li>
  </ol>
</template>

<style scoped>
.feed-list {
  list-style: none;
  padding: 0;
  display: grid;
  gap: 1rem;
}
</style>
