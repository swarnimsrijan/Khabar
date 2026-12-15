# 0004: Vue web app and Flutter mobile app

**Status:** Accepted (2026-12-16)

## Context
Khabar needs a web app and Android/iOS apps. The owner chose Vue for the web and Flutter for
mobile.

## Decision
- **Web** (`apps/web`): Vue 3, TypeScript, Vite, Vue Router, Pinia for client state, Vitest for
  tests. A static build served from a CDN or object storage; talks only to the gateway.
- **Mobile** (`apps/mobile`): Flutter with Riverpod, go_router and dio; offline saved stories;
  talks only to the gateway.
- Both share the API contract (OpenAPI, generated clients), not UI code.

## Consequences
- Two UI codebases; product behaviour is kept consistent through the shared API and design notes.
- The gateway needs CORS for the web origin and stable, versioned `/v1` routes.
