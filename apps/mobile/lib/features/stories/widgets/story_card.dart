import 'package:material_ui/material_ui.dart';

import '../../../shared/widgets/widgets.dart';
import '../models.dart';
import 'source_list.dart';
import 'story_meta.dart';

class StoryCard extends StatelessWidget {
  const StoryCard({super.key, required this.story, this.openLink = openInBrowser});

  final StorySummary story;
  final LinkOpener openLink;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            StoryMeta(story),
            const SizedBox(height: 8),
            Text(story.headline, style: theme.textTheme.titleMedium),
            const SizedBox(height: 4),
            Text(story.summary),
            if (story.topics.isNotEmpty) ...[const SizedBox(height: 8), ChipList(story.topics)],
            const SizedBox(height: 8),
            SourceList(story.sources, openLink: openLink),
          ],
        ),
      ),
    );
  }
}
