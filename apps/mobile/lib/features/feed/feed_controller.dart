import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api_client.dart';
import 'feed_api.dart';
import 'models.dart';

enum FeedStatus { idle, loading, ready, error }

class FeedState {
  const FeedState({
    this.stories = const [],
    this.nextCursor,
    this.status = FeedStatus.idle,
    this.error,
    this.loadedOnce = false,
  });

  final List<StorySummary> stories;
  final String? nextCursor;
  final FeedStatus status;
  final String? error;
  final bool loadedOnce;

  bool get hasMore => !loadedOnce || nextCursor != null;

  FeedState copyWith({
    List<StorySummary>? stories,
    String? Function()? nextCursor,
    FeedStatus? status,
    String? Function()? error,
    bool? loadedOnce,
  }) =>
      FeedState(
        stories: stories ?? this.stories,
        nextCursor: nextCursor != null ? nextCursor() : this.nextCursor,
        status: status ?? this.status,
        error: error != null ? error() : this.error,
        loadedOnce: loadedOnce ?? this.loadedOnce,
      );
}

final feedControllerProvider = NotifierProvider<FeedController, FeedState>(FeedController.new);

/// The personalized feed. Pages are appended by cursor; only one request is
/// in flight at a time (repeated refresh or "load more" share it), and a
/// story that shows up on two pages is kept once.
class FeedController extends Notifier<FeedState> {
  Future<void>? _inFlight;

  @override
  FeedState build() => const FeedState();

  Future<void> refresh() => _load(reset: true);

  Future<void> loadMore() => _load(reset: false);

  Future<void> _load({required bool reset}) {
    final running = _inFlight;
    if (running != null) return running;
    if (!reset && !state.hasMore) return Future.value();
    state = state.copyWith(status: FeedStatus.loading, error: () => null);
    final future = _fetch(reset).whenComplete(() => _inFlight = null);
    _inFlight = future;
    return future;
  }

  Future<void> _fetch(bool reset) async {
    try {
      final page = await ref.read(feedApiProvider).fetch(reset ? null : state.nextCursor);
      final base = reset ? const <StorySummary>[] : state.stories;
      final seen = {for (final s in base) s.id};
      final added = [for (final s in page.items) if (seen.add(s.id)) s];
      state = state.copyWith(
        stories: [...base, ...added],
        nextCursor: () => page.nextCursor,
        status: FeedStatus.ready,
        loadedOnce: true,
      );
    } catch (e) {
      state = state.copyWith(status: FeedStatus.error, error: () => ApiException.from(e).message);
    }
  }
}
