import 'package:material_ui/material_ui.dart';
import 'package:go_router/go_router.dart';

import '../../stories/stories.dart';

/// The stories of the feed, in order, one card each.
class FeedList extends StatelessWidget {
  const FeedList(this.stories, {super.key});

  final List<StorySummary> stories;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      for (final story in stories)
        StoryCard(key: ValueKey(story.id), story: story, onOpen: () => context.push(storyLocation(story.id))),
    ],
  );
}
