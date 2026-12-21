import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../shared/widgets/widgets.dart';
import 'feed_controller.dart';
import 'widgets/feed_list.dart';

class FeedScreen extends ConsumerStatefulWidget {
  const FeedScreen({super.key});

  @override
  ConsumerState<FeedScreen> createState() => _FeedScreenState();
}

class _FeedScreenState extends ConsumerState<FeedScreen> {
  @override
  void initState() {
    super.initState();
    Future.microtask(() {
      if (ref.read(feedControllerProvider).status == FeedStatus.idle) {
        ref.read(feedControllerProvider.notifier).refresh();
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final feed = ref.watch(feedControllerProvider);
    final controller = ref.read(feedControllerProvider.notifier);
    final loading = feed.status == FeedStatus.loading;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Your briefing'),
        actions: [
          IconButton(
            tooltip: 'Refresh',
            icon: const Icon(Icons.refresh),
            onPressed: loading ? null : controller.refresh,
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: controller.refresh,
        child: ListView(
          padding: const EdgeInsets.all(12),
          children: [
            if (feed.status == FeedStatus.error)
              ErrorBanner(
                message: feed.error ?? 'Something went wrong.',
                onRetry: feed.items.isEmpty ? controller.refresh : controller.loadMore,
              ),
            if (feed.status == FeedStatus.ready && feed.items.isEmpty)
              const EmptyMessage('Nothing here yet. Follow a few topics or companies and your briefing will fill up.'),
            FeedList(feed.items),
            if (loading) const ListLoading(),
            if (feed.status == FeedStatus.ready && feed.hasMore && feed.items.isNotEmpty)
              Center(
                child: OutlinedButton(onPressed: controller.loadMore, child: const Text('Load more')),
              ),
          ],
        ),
      ),
    );
  }
}
