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

| Path | What |
|---|---|
| `lib/core/api_client.dart` | Dio with 5 s connect / 10 s receive timeouts; errors become `ApiException` with a user message and the gateway `X-Request-Id` |
| `lib/core/config.dart` | `KHABAR_API_URL` (`--dart-define`), default `http://127.0.0.1:8080`. No secrets: they would ship inside the app |
| `lib/features/feed` | Briefing feed: cursor pages, one request in flight, de-duplicated stories, story cards with claim labels (Reported / Analysis / Possible outcome), event vs update time, source links |
| `test/helpers/fakes.dart` | `FakeAdapter` / `fakeDio` for HTTP in tests |

Notes:

- App id `com.swarnimsrijan.khabar` (Android `applicationId`, iOS bundle id). It cannot change once
  published to a store.
- Release builds must use an `https://` API URL (Android and iOS block cleartext HTTP by default).
- Source links open only `http(s)` URLs, in the external browser.
- Material widgets come from `package:material_ui` (Flutter 3.47+ deprecates `flutter/material.dart`).
