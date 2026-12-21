import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../shared/pagination/paginated_notifier.dart';
import '../stories/stories.dart';
import 'data/feed_api.dart';

typedef FeedState = PageState<StorySummary>;
typedef FeedStatus = LoadStatus;

final feedControllerProvider = NotifierProvider<FeedController, FeedState>(FeedController.new);

/// The personalized feed: cursor pages of stories, kept while the app runs.
class FeedController extends PaginatedNotifier<StorySummary> {
  @override
  Future<FeedPage> fetchPage(String? cursor) => ref.read(feedApiProvider).fetch(cursor);

  @override
  String keyOf(StorySummary item) => item.id;
}
