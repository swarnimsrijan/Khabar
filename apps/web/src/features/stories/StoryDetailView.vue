<script setup lang="ts">
import { computed } from 'vue'
import { useResource } from '@/shared/composables/useResource'
import { ChipList, PageContainer, StatusMessage } from '@/shared/ui'
import { fetchStory } from './api'
import ClaimBadge from './components/ClaimBadge.vue'
import SourceList from './components/SourceList.vue'
import StoryMeta from './components/StoryMeta.vue'
import type { SourceRef } from './types'

const props = defineProps<{ id: string }>()

const {
  data: story,
  status,
  error,
  reload,
} = useResource(
  () => props.id,
  (id, signal) => fetchStory(id, { signal }),
)

const notFound = computed(() => error.value?.status === 404)

const sourcesById = computed(
  () => new Map((story.value?.sources ?? []).map((s) => [s.articleId, s] as const)),
)

function citations(ids: string[]): SourceRef[] {
  return ids.flatMap((id) => sourcesById.value.get(id) ?? [])
}
</script>

<template>
  <PageContainer as="article" class="story" aria-labelledby="story-title">
    <RouterLink :to="{ name: 'feed' }" class="story__back">← Your briefing</RouterLink>

    <StatusMessage v-if="status === 'loading'" variant="loading" />

    <template v-else-if="status === 'error'">
      <h1 v-if="notFound" id="story-title">Story not found</h1>
      <StatusMessage variant="error">
        {{ notFound ? 'This story is not available. It may have been removed.' : error?.message }}
        <button v-if="!notFound" type="button" @click="reload()">Try again</button>
      </StatusMessage>
    </template>

    <template v-else-if="story">
      <header>
        <StoryMeta :story="story" />
        <h1 id="story-title" class="story__headline">{{ story.headline }}</h1>
        <ChipList :items="story.topics" label="Topics" />
      </header>

      <section v-if="story.claims.length" aria-labelledby="claims-title">
        <h2 id="claims-title">What we know</h2>
        <ul class="claims">
          <li v-for="(claim, i) in story.claims" :key="i" class="claim">
            <ClaimBadge :kind="claim.kind" />
            <p class="claim__text">{{ claim.text }}</p>
            <SourceList
              :sources="citations(claim.sourceIds)"
              :max="citations(claim.sourceIds).length"
            />
          </li>
        </ul>
      </section>
      <p v-else class="story__summary">{{ story.summary }}</p>

      <section aria-labelledby="sources-title">
        <h2 id="sources-title">All sources</h2>
        <ul class="sources">
          <li v-for="source in story.sources" :key="source.articleId">
            <a :href="source.url" target="_blank" rel="noopener noreferrer">{{
              source.title || source.publisher
            }}</a>
            <span class="muted"> — {{ source.publisher }}</span>
          </li>
        </ul>
      </section>

      <section v-if="story.related.length" aria-labelledby="related-title">
        <h2 id="related-title">Related coverage</h2>
        <ul class="related">
          <li v-for="item in story.related" :key="item.id">
            <RouterLink :to="{ name: 'story', params: { id: item.id } }">{{
              item.headline
            }}</RouterLink>
            <span class="muted"> — {{ item.sources[0]?.publisher }}</span>
          </li>
        </ul>
      </section>
    </template>
  </PageContainer>
</template>

<style scoped>
.story__back {
  display: inline-block;
  margin-bottom: 1rem;
}
.story__headline {
  margin: 0.5rem 0;
  font-size: 1.6rem;
  line-height: 1.25;
}
h2 {
  font-size: 1.05rem;
  margin: 1.5rem 0 0.5rem;
}
.claims,
.sources,
.related {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  gap: 0.75rem;
}
.claim {
  border-left: 3px solid var(--border);
  padding-left: 0.75rem;
}
.claim__text {
  margin: 0.35rem 0;
}
.muted {
  color: var(--muted);
}
</style>
