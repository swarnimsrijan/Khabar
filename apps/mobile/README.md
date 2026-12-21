# Khabar mobile

Flutter app for Android and iOS (web build too). Riverpod for state, go_router, dio. Talks only to
the API gateway.

```sh
flutter pub get
flutter analyze          # "No issues found!"
flutter test
flutter run -d chrome --dart-define=KHABAR_API_URL=http://127.0.0.1:8080
flutter run -d emulator-5554 --dart-define=KHABAR_API_URL=http://10.0.2.2:8080   # Android emulator → host
```

The code is split by feature, the same way as the web app. A feature owns its API calls, state and
widgets, and exposes them through one barrel file (`features/<name>/<name>.dart`).
`test/architecture_test.dart` fails if code outside a feature imports anything else from it, or if
`lib/shared` imports a feature.

| Path | What |
|---|---|
| `lib/app` | `KhabarApp`, light and dark themes, the router and the not-found screen |
| `lib/features/stories` | Story models and widgets: `StoryCard`, `StoryMeta` (claim label: Reported / Analysis / Possible outcome; event vs update time), `SourceList` (http(s) links only), `ClaimBadge` |
| `lib/features/feed` | `/v1/feed` client (`data/feed_api.dart`), `FeedController` and `FeedScreen` |
| `lib/shared/api/api_client.dart` | Dio with 5 s connect / 10 s receive timeouts; errors become `ApiException` with a user message and the gateway `X-Request-Id` |
| `lib/shared/config.dart` | `KHABAR_API_URL` (`--dart-define`), default `http://127.0.0.1:8080`. No secrets: they would ship inside the app |
| `lib/shared/pagination` | `PaginatedNotifier<T>`: cursor pages, one request in flight, de-duplicated items |
| `lib/shared/widgets`, `lib/shared/format` | `ErrorBanner`, `EmptyMessage`, `ListLoading`, `ChipList`; `formatDate` |
| `test/helpers/fakes.dart` | `FakeAdapter` / `fakeDio` for HTTP in tests |

To add a feature, create `lib/features/<name>/<name>.dart` exporting its public parts, then add its
routes in `lib/app/router.dart`.

Notes:

- App id `com.swarnimsrijan.khabar` (Android `applicationId`, iOS bundle id). It cannot change once
  published to a store.
- Release builds must use an `https://` API URL (Android and iOS block cleartext HTTP by default).
- Source links open only `http(s)` URLs, in the external browser.
- Material widgets come from `package:material_ui` (Flutter 3.47+ deprecates `flutter/material.dart`).
