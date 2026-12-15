<script setup lang="ts">
import { computed } from 'vue'
import type { ClaimKind } from '@/api/types'

const props = defineProps<{ kind: ClaimKind }>()

const label = computed(
  () => ({ fact: 'Reported', analysis: 'Analysis', forecast: 'Possible outcome' })[props.kind],
)
</script>

<template>
  <span class="badge" :class="`badge--${kind}`" :data-kind="kind">{{ label }}</span>
</template>

<style scoped>
.badge {
  display: inline-block;
  padding: 0.1rem 0.5rem;
  border-radius: 999px;
  font-size: 0.75rem;
  font-weight: 600;
  border: 1px solid currentColor;
}
.badge--fact {
  color: var(--fact);
}
.badge--analysis {
  color: var(--analysis);
}
.badge--forecast {
  color: var(--forecast);
}
</style>
