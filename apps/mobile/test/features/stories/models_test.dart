import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/features/feed/feed.dart';
import 'package:khabar/features/stories/stories.dart';

import '../../helpers/fakes.dart';

void main() {
  test('parses a feed page', () {
    final page = parseFeedPage(pageJson(['1', '2'], 'c1'));
    expect(page.items.map((s) => s.id), ['1', '2']);
    expect(page.nextCursor, 'c1');
    final story = page.items.first;
    expect(story.kind, ClaimKind.fact);
    expect(story.eventAt, DateTime.utc(2026, 12, 10, 9));
    expect(story.sources.single.url.host, 'news.example.com');
  });

  test('an unknown claim kind is never shown as a fact', () {
    expect(ClaimKind.parse('rumour'), ClaimKind.analysis);
    expect(ClaimKind.parse(null), ClaimKind.analysis);
  });

  test('only http(s) source links count as web links', () {
    SourceRef source(String url) => SourceRef.fromJson({
          'articleId': 'a', 'publisher': 'p', 'title': 't', 'url': url, 'publishedAt': '2026-12-10T10:00:00Z',
        });
    expect(source('https://x.example').isWebLink, isTrue);
    expect(source('javascript:alert(1)').isWebLink, isFalse);
    expect(source('file:///etc/passwd').isWebLink, isFalse);
  });
}
