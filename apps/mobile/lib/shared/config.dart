/// Build-time configuration (pass with `--dart-define`). Never put secrets
/// here: they end up inside the app.
class AppConfig {
  const AppConfig._();

  /// The API gateway. Android emulators reach the host as 10.0.2.2.
  static const apiBaseUrl = String.fromEnvironment('KHABAR_API_URL', defaultValue: 'http://127.0.0.1:8080');
}
