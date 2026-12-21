import 'package:intl/intl.dart';

/// A short, locale-aware date in the reader's time zone, such as "Dec 10, 2026".
String formatDate(DateTime value, [String? locale]) => DateFormat.yMMMd(locale).format(value.toLocal());
