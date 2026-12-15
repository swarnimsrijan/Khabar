import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'feed_controller.dart';
import 'story_card.dart';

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
              MaterialBanner(
                content: Text(feed.error ?? 'Something went wrong.'),
                actions: [
                  TextButton(
                    onPressed: feed.stories.isEmpty ? controller.refresh : controller.loadMore,
                    child: const Text('Try again'),
                  ),
                ],
              ),
            if (feed.status == FeedStatus.ready && feed.stories.isEmpty)
              const Padding(
                padding: EdgeInsets.all(24),
                child: Text('Nothing here yet. Follow a few topics or companies and your briefing will fill up.'),
              ),
            for (final story in feed.stories) StoryCard(key: ValueKey(story.id), story: story),
            if (loading) const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator())),
            if (feed.status == FeedStatus.ready && feed.hasMore && feed.stories.isNotEmpty)
              Center(child: OutlinedButton(onPressed: controller.loadMore, child: const Text('Load more'))),
          ],
        ),
      ),
    );
  }
}
