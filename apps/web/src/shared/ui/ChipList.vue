<script setup lang="ts">
defineProps<{ items: string[]; label: string }>()
</script>

<template>
  <ul v-if="items.length" class="chips" :aria-label="label">
    <li v-for="item in items" :key="item" class="chip">{{ item }}</li>
  </ul>
</template>

<style scoped>
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  list-style: none;
  padding: 0;
  margin: 0 0 0.5rem;
  font-size: 0.8rem;
}
.chip {
  background: var(--chip);
  padding: 0.1rem 0.5rem;
  border-radius: 6px;
}
</style>
