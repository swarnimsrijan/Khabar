import 'package:material_ui/material_ui.dart';

/// The Khabar blue, also used for "Analysis" labels.
const _seed = Color(0xFF2459A8);

final lightTheme = ThemeData(colorSchemeSeed: _seed, useMaterial3: true);
final darkTheme = ThemeData(colorSchemeSeed: _seed, brightness: Brightness.dark, useMaterial3: true);
