import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/features/stories/stories.dart';

import '../../helpers/fakes.dart';

Widget app(Widget child) => MaterialApp(home: Scaffold(body: child));

void main() {
  group('StoryCard', () {
    testWidgets('labels reported facts, analysis and forecasts differently', (tester) async {
      for (final (kind, label) in [('fact', 'Reported'), ('analysis', 'Analysis'), ('forecast', 'Possible outcome')]) {
        await tester.pumpWidget(app(StoryCard(story: StorySummary.fromJson(storyJson('1', kind: kind)))));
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
      await tester.pumpWidget(
        app(
          StoryCard(
            story: StorySummary.fromJson(storyJson('1', sources: sources)),
            openLink: (url) async {
              opened.add(url);
              return true;
            },
          ),
        ),
      );
      expect(find.text('+1 more'), findsOneWidget);
      await tester.tap(find.byKey(const ValueKey('source-a0')));
      await tester.tap(find.byKey(const ValueKey('source-a1')));
      expect(opened, [Uri.parse('https://a.example/1')]);
    });

    testWidgets('flags a story without sources', (tester) async {
      await tester.pumpWidget(app(StoryCard(story: StorySummary.fromJson(storyJson('1', sources: [])))));
      expect(find.text('none yet'), findsOneWidget);
    });
  });

  testWidgets('StoryMeta shows event time before update time', (tester) async {
    await tester.pumpWidget(app(StoryMeta(StorySummary.fromJson(storyJson('1')))));
    final texts = tester.widgetList<Text>(find.byType(Text)).map((t) => t.data ?? '').toList();
    final happened = texts.indexWhere((t) => t.startsWith('Happened '));
    final updated = texts.indexWhere((t) => t.startsWith('Updated '));
    expect(happened, isNonNegative);
    expect(updated, greaterThan(happened));
  });

  testWidgets('SourceList respects a custom limit', (tester) async {
    final sources = [
      for (var i = 0; i < 3; i++)
        SourceRef.fromJson({
          'articleId': 'a$i',
          'publisher': 'P$i',
          'title': 't',
          'url': 'https://x.example/$i',
          'publishedAt': '2026-12-10T10:00:00Z',
        }),
    ];
    await tester.pumpWidget(app(SourceList(sources, max: 1)));
    expect(find.byType(TextButton), findsOneWidget);
    expect(find.text('+2 more'), findsOneWidget);
  });
}
