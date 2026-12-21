<template>
  <header class="topbar">
    <RouterLink to="/" class="brand">Khabar</RouterLink>
    <span class="tagline">News with context</span>
  </header>
</template>

<style scoped>
.topbar {
  display: flex;
  align-items: baseline;
  gap: 0.75rem;
  padding: 0.75rem 1.25rem;
  border-bottom: 1px solid var(--border);
}
.brand {
  font-weight: 800;
  font-size: 1.3rem;
  color: var(--text);
  text-decoration: none;
}
.tagline {
  color: var(--muted);
}
</style>
