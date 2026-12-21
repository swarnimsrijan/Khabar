# Khabar web

Vue 3 + TypeScript + Vite. Talks only to the API gateway (`/v1/**`).

```sh
# Node 22.18+ or 24 (see .nvmrc); on this machine: export PATH=/opt/homebrew/opt/node@24/bin:$PATH
npm install
npm run dev          # http://127.0.0.1:5173, proxies /v1 to the gateway (KHABAR_GATEWAY_URL, default http://127.0.0.1:8080)
npm run test:unit    # Vitest (jsdom)
npm run lint         # oxlint + eslint
npm run build        # type-check + production build into dist/
```

The code is split by feature. A feature owns its API calls, state, components and pages, and
exposes them through its `index.ts`. ESLint rejects deep imports into another feature
(`app/feature-boundaries` in `eslint.config.ts`).

| Path | What |
|---|---|
| `src/app` | Shell: `App.vue`, header, router, not-found page |
| `src/features/stories` | Story types and components: `StoryCard`, `StoryMeta` (claim label, event vs update time), `SourceList`, `ClaimBadge` |
| `src/features/feed` | `/v1/feed` client, the Pinia feed store and `FeedView` |
| `src/shared/api` | Typed gateway client: JSON, 10 s timeout, errors carry the `X-Request-Id` |
| `src/shared/composables` | `usePaginatedList`: cursor pages, one request in flight, de-duplicated items |
| `src/shared/ui` | Building blocks with no domain knowledge: `PageContainer`, `StatusMessage`, `ChipList` |
| `src/shared/lib`, `src/shared/styles` | Formatting helpers; design tokens and base styles |
| `**/__tests__`, `**/testing` | Tests next to the code, and their fixtures (kept out of the app build) |

To add a feature, create `src/features/<name>/` with an `index.ts`, then add its routes in `src/app/router.ts`.

Every story shows whether it is a reported fact, analysis or a forecast, and links its sources.
