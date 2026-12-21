import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/features/feed/feed.dart';
import 'package:khabar/features/stories/stories.dart';
import 'package:khabar/shared/api/api_client.dart';

import '../../helpers/fakes.dart';

Widget app(Widget child, {List overrides = const []}) => ProviderScope(
  overrides: [...overrides],
  child: MaterialApp(home: child),
);

void main() {
  group('FeedScreen', () {
    late FakeAdapter adapter;
    setUp(() => adapter = FakeAdapter());
    List overrides() => [dioProvider.overrideWithValue(fakeDio(adapter))];

    testWidgets('loads the feed and offers more pages', (tester) async {
      adapter.reply(pageJson(['1', '2'], 'c1'));
      adapter.reply(pageJson(['3'], null));
      await tester.pumpWidget(app(const FeedScreen(), overrides: overrides()));
      await tester.pumpAndSettle();
      expect(find.byType(StoryCard), findsNWidgets(2));
      await tester.tap(find.text('Load more'));
      await tester.pumpAndSettle();
      expect(find.byType(StoryCard), findsNWidgets(3));
      expect(find.text('Load more'), findsNothing);
    });

    testWidgets('shows an empty state', (tester) async {
      adapter.reply(pageJson([], null));
      await tester.pumpWidget(app(const FeedScreen(), overrides: overrides()));
      await tester.pumpAndSettle();
      expect(find.textContaining('Nothing here yet'), findsOneWidget);
    });

    testWidgets('shows an error with a retry', (tester) async {
      adapter.reply({}, status: 403);
      adapter.reply(pageJson(['1'], null));
      await tester.pumpWidget(app(const FeedScreen(), overrides: overrides()));
      await tester.pumpAndSettle();
      expect(find.textContaining('sign in'), findsOneWidget);
      await tester.tap(find.text('Try again'));
      await tester.pumpAndSettle();
      expect(find.byType(StoryCard), findsOneWidget);
    });
  });
}
