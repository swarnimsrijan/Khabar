<script setup lang="ts">
/**
 * One place for the three list states. `error` is announced at once
 * (role=alert), `loading` politely; `empty` is plain text.
 */
defineProps<{ variant: 'error' | 'empty' | 'loading' }>()
</script>

<template>
  <p v-if="variant === 'error'" role="alert" class="status status--error"><slot /></p>
  <p v-else-if="variant === 'loading'" aria-live="polite" class="status status--loading">
    <slot>Loading…</slot>
  </p>
  <p v-else class="status status--empty"><slot /></p>
</template>

<style scoped>
.status--error {
  color: var(--forecast);
}
.status--loading,
.status--empty {
  color: var(--muted);
}
</style>
