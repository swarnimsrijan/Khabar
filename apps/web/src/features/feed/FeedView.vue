<script setup lang="ts">
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import { PageContainer, StatusMessage } from '@/shared/ui'
import FeedList from './components/FeedList.vue'
import { useFeedStore } from './store'

const feed = useFeedStore()
const { stories, status, error, hasMore } = storeToRefs(feed)

onMounted(() => {
  if (status.value === 'idle') feed.refresh()
})

function retry() {
  return stories.value.length ? feed.loadMore() : feed.refresh()
}
</script>

<template>
  <PageContainer aria-labelledby="feed-title">
    <div class="feed__title-row">
      <h1 id="feed-title">Your briefing</h1>
      <button type="button" :disabled="status === 'loading'" @click="feed.refresh()">
        Refresh
      </button>
    </div>

    <StatusMessage v-if="status === 'error'" variant="error">
      {{ error }}
      <button type="button" @click="retry">Try again</button>
    </StatusMessage>

    <StatusMessage v-if="status === 'ready' && !stories.length" variant="empty">
      Nothing here yet. Follow a few topics or companies and your briefing will fill up.
    </StatusMessage>

    <FeedList :stories="stories" />

    <StatusMessage v-if="status === 'loading'" variant="loading" />

    <button
      v-if="status === 'ready' && hasMore && stories.length"
      type="button"
      class="feed__more"
      @click="feed.loadMore()"
    >
      Load more
    </button>
  </PageContainer>
</template>

<style scoped>
.feed__title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.feed__more {
  display: block;
  margin: 1rem auto;
}
</style>
