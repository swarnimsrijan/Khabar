import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../api/api_client.dart';

enum LoadStatus { idle, loading, ready, error }

/// One cursor page of any list. `nextCursor` is null on the last page.
class CursorPage<T> {
  const CursorPage({required this.items, required this.nextCursor});

  final List<T> items;
  final String? nextCursor;

  factory CursorPage.fromJson(Map<String, dynamic> json, T Function(Map<String, dynamic>) itemFromJson) => CursorPage(
    items: [for (final i in (json['items'] as List? ?? const [])) itemFromJson(i as Map<String, dynamic>)],
    nextCursor: json['nextCursor'] as String?,
  );
}

class PageState<T> {
  const PageState({
    this.items = const [],
    this.nextCursor,
    this.status = LoadStatus.idle,
    this.error,
    this.loadedOnce = false,
  });

  final List<T> items;
  final String? nextCursor;
  final LoadStatus status;
  final String? error;
  final bool loadedOnce;

  bool get hasMore => !loadedOnce || nextCursor != null;

  PageState<T> copyWith({
    List<T>? items,
    String? Function()? nextCursor,
    LoadStatus? status,
    String? Function()? error,
    bool? loadedOnce,
  }) => PageState(
    items: items ?? this.items,
    nextCursor: nextCursor != null ? nextCursor() : this.nextCursor,
    status: status ?? this.status,
    error: error != null ? error() : this.error,
    loadedOnce: loadedOnce ?? this.loadedOnce,
  );
}

/// Cursor paging for any list. Only one request is in flight at a time
/// (repeated refresh or "load more" calls share it), an item that shows up
/// on two pages is kept once, and a failed page keeps what was loaded.
abstract class PaginatedNotifier<T> extends Notifier<PageState<T>> {
  Future<void>? _inFlight;

  /// Fetches the page after [cursor] (the first page when null).
  Future<CursorPage<T>> fetchPage(String? cursor);

  /// A stable identity used to drop duplicates across pages.
  String keyOf(T item);

  @override
  PageState<T> build() => PageState<T>();

  Future<void> refresh() => _load(reset: true);

  Future<void> loadMore() => _load(reset: false);

  Future<void> _load({required bool reset}) {
    final running = _inFlight;
    if (running != null) return running;
    if (!reset && !state.hasMore) return Future.value();
    state = state.copyWith(status: LoadStatus.loading, error: () => null);
    final future = _fetch(reset).whenComplete(() => _inFlight = null);
    _inFlight = future;
    return future;
  }

  Future<void> _fetch(bool reset) async {
    try {
      final page = await fetchPage(reset ? null : state.nextCursor);
      final base = reset ? <T>[] : state.items;
      final seen = {for (final item in base) keyOf(item)};
      final added = [
        for (final item in page.items)
          if (seen.add(keyOf(item))) item,
      ];
      state = state.copyWith(
        items: [...base, ...added],
        nextCursor: () => page.nextCursor,
        status: LoadStatus.ready,
        loadedOnce: true,
      );
    } catch (e) {
      state = state.copyWith(status: LoadStatus.error, error: () => ApiException.from(e).message);
    }
  }
}
