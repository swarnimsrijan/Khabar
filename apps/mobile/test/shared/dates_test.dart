import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/shared/format/dates.dart';

void main() {
  test('formats a date as a short day, month and year', () {
    expect(formatDate(DateTime(2026, 12, 10, 12), 'en_US'), 'Dec 10, 2026');
  });
}
