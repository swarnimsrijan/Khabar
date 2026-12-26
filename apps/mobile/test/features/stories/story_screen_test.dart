import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/app/app.dart';
import 'package:khabar/features/stories/stories.dart';
import 'package:khabar/shared/api/api_client.dart';

import '../../helpers/fakes.dart';

void main() {
  late FakeAdapter adapter;
  setUp(() => adapter = FakeAdapter());

  Widget app(Widget child) => ProviderScope(
    overrides: [dioProvider.overrideWithValue(fakeDio(adapter))],
    child: MaterialApp(home: child),
  );

  test('a story parses with its claims, and citations skip unknown sources', () {
    final detail = StoryDetail.fromJson(storyDetailJson('article-1'));
    expect(detail.story.id, 'article-1');
    expect(detail.language, 'en');
    expect(detail.related.single.headline, 'Related article-1');
    expect(detail.citationsOf(detail.claims.single).map((s) => s.articleId), ['a-article-1']);
  });

  test('the api escapes the id and maps errors', () async {
    final api = StoryApi(fakeDio(adapter));
    adapter.reply(storyDetailJson('x'));
    await api.fetch('article-1/../x');
    expect(adapter.requests.single.uri.path, '/v1/stories/article-1%2F..%2Fx');
    adapter.reply({}, status: 404);
    expect(api.fetch('article-2'), throwsA(isA<ApiException>().having((e) => e.status, 'status', 404)));
  });

  testWidgets('shows the claim with its sources, all sources and related coverage', (tester) async {
    adapter.reply(storyDetailJson('article-7'));
    final opened = <Uri>[];
    await tester.pumpWidget(
      app(
        StoryScreen(
          id: 'article-7',
          openLink: (url) async {
            opened.add(url);
            return true;
          },
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Headline article-7'), findsOneWidget);
    expect(find.text('Claim article-7'), findsOneWidget);
    expect(find.text('Related article-7'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('all-source-a-article-7')));
    expect(opened, [Uri.parse('https://news.example.com/a')]);
  });

  testWidgets('says when a story does not exist, without a retry', (tester) async {
    adapter.reply({}, status: 404);
    await tester.pumpWidget(app(const StoryScreen(id: 'article-404')));
    await tester.pumpAndSettle();
    expect(find.textContaining('not available'), findsOneWidget);
    expect(find.text('Try again'), findsNothing);
  });

  testWidgets('offers a retry on other errors', (tester) async {
    adapter.reply({}, status: 503);
    adapter.reply(storyDetailJson('article-1'));
    await tester.pumpWidget(app(const StoryScreen(id: 'article-1')));
    await tester.pumpAndSettle();
    expect(find.textContaining('our side'), findsOneWidget);
    expect(adapter.requests, hasLength(1));
    await tester.tap(find.text('Try again'));
    await tester.pumpAndSettle();
    expect(find.text('Headline article-1'), findsOneWidget);
  });

  testWidgets('tapping a headline in the feed opens the story screen', (tester) async {
    adapter.reply(pageJson(['article-5'], null));
    adapter.reply(storyDetailJson('article-5'));
    await tester.pumpWidget(
      ProviderScope(overrides: [dioProvider.overrideWithValue(fakeDio(adapter))], child: const KhabarApp()),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const ValueKey('open-article-5')));
    await tester.pumpAndSettle();
    expect(find.byType(StoryScreen), findsOneWidget);
    expect(find.text('Claim article-5'), findsOneWidget);
    expect(adapter.requests.last.uri.path, '/v1/stories/article-5');
  });
}
