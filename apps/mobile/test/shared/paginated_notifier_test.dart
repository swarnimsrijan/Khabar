import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/shared/api/api_client.dart';
import 'package:khabar/shared/pagination/paginated_notifier.dart';

/// Serves pages from a queue so the generic paging can be tested without HTTP.
class _Numbers extends PaginatedNotifier<int> {
  static final pages = <Object>[];
  static final cursors = <String?>[];

  @override
  Future<CursorPage<int>> fetchPage(String? cursor) async {
    cursors.add(cursor);
    final next = pages.removeAt(0);
    if (next is Exception) throw next;
    return next as CursorPage<int>;
  }

  @override
  String keyOf(int item) => '$item';
}

final _numbers = NotifierProvider<_Numbers, PageState<int>>(_Numbers.new);

void main() {
  late ProviderContainer container;
  setUp(() {
    _Numbers.pages.clear();
    _Numbers.cursors.clear();
    container = ProviderContainer();
  });
  tearDown(() => container.dispose());

  test('passes the cursor along and stops at the last page', () async {
    _Numbers.pages.addAll([
      const CursorPage(items: [1, 2], nextCursor: 'c1'),
      const CursorPage(items: [2, 3], nextCursor: null),
    ]);
    final list = container.read(_numbers.notifier);
    await list.refresh();
    await list.loadMore();
    await list.loadMore();
    expect(_Numbers.cursors, [null, 'c1']);
    expect(container.read(_numbers).items, [1, 2, 3]);
    expect(container.read(_numbers).hasMore, isFalse);
  });

  test('shows the API message on failure', () async {
    _Numbers.pages.add(ApiException('Not found.', status: 404));
    await container.read(_numbers.notifier).refresh();
    expect(container.read(_numbers).status, LoadStatus.error);
    expect(container.read(_numbers).error, 'Not found.');
  });

  test('parses a cursor page from JSON', () {
    final page = CursorPage.fromJson({
      'items': [
        {'n': 1},
      ],
      'nextCursor': null,
    }, (j) => j['n'] as int);
    expect(page.items, [1]);
    expect(page.nextCursor, isNull);
  });
}
