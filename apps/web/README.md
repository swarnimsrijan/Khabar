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

| Path | What |
|---|---|
| `src/api` | Typed gateway client: JSON, 10 s timeout, errors carry the `X-Request-Id` |
| `src/stores/feed.ts` | Feed state: cursor pages, one request in flight, de-duplicated stories |
| `src/components/StoryCard.vue` | Story card: claim label (reported / analysis / possible outcome), event vs update time, source links |
| `src/views` | Routed pages |

Every story shows whether it is a reported fact, analysis or a forecast, and links its sources.
