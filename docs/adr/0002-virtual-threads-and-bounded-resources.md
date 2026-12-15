# 0002: Virtual threads with bounded resources

**Status:** Accepted (2026-12-16)

## Context
Most work is I/O: HTTP to publishers and model providers, database and cache calls. The owner
wants a concurrent Java backend. Reactive code is harder to read and debug; Java 21 virtual
threads make blocking code cheap.

## Decision
- `spring.threads.virtual.enabled=true` in every service: requests, `@Async` and scheduled work
  run on virtual threads. Code stays plain blocking Java.
- What threads wait on is always bounded: Hikari pool size and connection timeout, a server-side
  `statement_timeout`, HTTP connect/read timeouts, Valkey timeouts.
- Fan-out work (polling many feeds, enriching many articles) goes through
  `libs/platform` `BoundedExecutor`: a global concurrency cap, a per-task deadline that starts when
  the task runs, and per-task outcomes so one failure never fails the batch.
- No unbounded in-memory queues; backpressure comes from the cap and the work queue.

## Consequences
- Avoid holding a lock (`synchronized`) around blocking I/O, which can pin a carrier thread; use
  `ReentrantLock` where a lock is needed.
- Thread-locals per request are cheap but not free; keep MDC usage small.
- Capacity is set by the bounded resources, so they are the tuning knobs (via the config server).
