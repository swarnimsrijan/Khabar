<script setup lang="ts">
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import StoryCard from '@/components/StoryCard.vue'
import { useFeedStore } from '@/stores/feed'

const feed = useFeedStore()
const { stories, status, error, hasMore } = storeToRefs(feed)

onMounted(() => {
  if (status.value === 'idle') feed.refresh()
})
</script>

<template>
  <section class="feed" aria-labelledby="feed-title">
    <div class="feed__title-row">
      <h1 id="feed-title">Your briefing</h1>
      <button type="button" :disabled="status === 'loading'" @click="feed.refresh()">
        Refresh
      </button>
    </div>

    <p v-if="status === 'error'" role="alert" class="feed__error">
      {{ error }}
      <button type="button" @click="stories.length ? feed.loadMore() : feed.refresh()">
        Try again
      </button>
    </p>

    <p v-if="status === 'ready' && !stories.length" class="feed__empty">
      Nothing here yet. Follow a few topics or companies and your briefing will fill up.
    </p>

    <ol class="feed__list">
      <li v-for="story in stories" :key="story.id"><StoryCard :story="story" /></li>
    </ol>

    <p v-if="status === 'loading'" aria-live="polite" class="feed__loading">Loading…</p>

    <button
      v-if="status === 'ready' && hasMore && stories.length"
      type="button"
      class="feed__more"
      @click="feed.loadMore()"
    >
      Load more
    </button>
  </section>
</template>

<style scoped>
.feed {
  max-width: 760px;
  margin: 0 auto;
  padding: 1.5rem 1rem 3rem;
}
.feed__title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.feed__list {
  list-style: none;
  padding: 0;
  display: grid;
  gap: 1rem;
}
.feed__error {
  color: var(--forecast);
}
.feed__more {
  display: block;
  margin: 1rem auto;
}
</style>
