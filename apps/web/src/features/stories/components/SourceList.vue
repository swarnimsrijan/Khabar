<script setup lang="ts">
import { computed } from 'vue'
import type { SourceRef } from '../types'

const props = withDefaults(defineProps<{ sources: SourceRef[]; max?: number }>(), { max: 3 })

const shown = computed(() => props.sources.slice(0, props.max))
const hidden = computed(() => Math.max(0, props.sources.length - props.max))
</script>

<template>
  <div class="sources">
    <span class="muted">Sources:</span>
    <template v-if="sources.length">
      <a
        v-for="source in shown"
        :key="source.articleId"
        :href="source.url"
        target="_blank"
        rel="noopener noreferrer"
        >{{ source.publisher }}</a
      >
      <span v-if="hidden" class="muted">+{{ hidden }} more</span>
    </template>
    <span v-else class="warning">none yet</span>
  </div>
</template>

<style scoped>
.sources {
  display: flex;
  gap: 0.6rem;
  flex-wrap: wrap;
  font-size: 0.85rem;
}
.muted {
  color: var(--muted);
}
.warning {
  color: var(--forecast);
}
</style>
