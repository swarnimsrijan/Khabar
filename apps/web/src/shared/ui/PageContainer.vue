<script setup lang="ts">
withDefaults(defineProps<{ as?: string }>(), { as: 'section' })
</script>

<template>
  <component :is="as" class="page"><slot /></component>
</template>

<style scoped>
.page {
  max-width: 760px;
  margin: 0 auto;
  padding: 1.5rem 1rem 3rem;
}
</style>
