import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/core/api_client.dart';
import 'package:khabar/features/feed/feed_screen.dart';
import 'package:khabar/features/feed/models.dart';
import 'package:khabar/features/feed/story_card.dart';

import '../../helpers/fakes.dart';

Widget app(Widget child, {List overrides = const []}) =>
    ProviderScope(overrides: [...overrides], child: MaterialApp(home: child));

void main() {
  group('StoryCard', () {
    testWidgets('labels reported facts, analysis and forecasts differently', (tester) async {
      for (final (kind, label) in [('fact', 'Reported'), ('analysis', 'Analysis'), ('forecast', 'Possible outcome')]) {
        await tester.pumpWidget(app(Scaffold(body: StoryCard(story: StorySummary.fromJson(storyJson('1', kind: kind))))));
        expect(find.text(label), findsOneWidget);
      }
    });

    testWidgets('opens only web source links and summarises extra ones', (tester) async {
      final sources = [
        for (final (i, url) in [
          (0, 'https://a.example/1'),
          (1, 'javascript:alert(1)'),
          (2, 'https://c.example/3'),
          (3, 'https://d.example/4'),
        ])
          {'articleId': 'a$i', 'publisher': 'P$i', 'title': 't', 'url': url, 'publishedAt': '2026-12-10T10:00:00Z'},
      ];
      final opened = <Uri>[];
      await tester.pumpWidget(app(Scaffold(
        body: StoryCard(
          story: StorySummary.fromJson(storyJson('1', sources: sources)),
          openLink: (url) async {
            opened.add(url);
            return true;
          },
        ),
      )));
      expect(find.text('+1 more'), findsOneWidget);
      await tester.tap(find.byKey(const ValueKey('source-a0')));
      await tester.tap(find.byKey(const ValueKey('source-a1')));
      expect(opened, [Uri.parse('https://a.example/1')]);
    });

    testWidgets('flags a story without sources', (tester) async {
      await tester.pumpWidget(app(Scaffold(body: StoryCard(story: StorySummary.fromJson(storyJson('1', sources: []))))));
      expect(find.text('none yet'), findsOneWidget);
    });
  });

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
