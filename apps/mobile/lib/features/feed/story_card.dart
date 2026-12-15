import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';
import 'package:url_launcher/url_launcher.dart';

import 'claim_badge.dart';
import 'models.dart';

typedef LinkOpener = Future<bool> Function(Uri url);

Future<bool> openInBrowser(Uri url) => launchUrl(url, mode: LaunchMode.externalApplication);

class StoryCard extends StatelessWidget {
  const StoryCard({super.key, required this.story, this.openLink = openInBrowser});

  static const maxSources = 3;

  final StorySummary story;
  final LinkOpener openLink;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final muted = theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    final date = DateFormat.yMMMd();
    final shown = story.sources.take(maxSources).toList();
    final more = story.sources.length - shown.length;

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(spacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
              ClaimBadge(story.kind),
              if (story.eventAt != null) Text('Happened ${date.format(story.eventAt!.toLocal())}', style: muted),
              Text('Updated ${date.format(story.updatedAt.toLocal())}', style: muted),
            ]),
            const SizedBox(height: 8),
            Text(story.headline, style: theme.textTheme.titleMedium),
            const SizedBox(height: 4),
            Text(story.summary),
            if (story.topics.isNotEmpty) ...[
              const SizedBox(height: 8),
              Wrap(spacing: 6, runSpacing: 6, children: [
                for (final t in story.topics) Chip(label: Text(t), visualDensity: VisualDensity.compact),
              ]),
            ],
            const SizedBox(height: 8),
            Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
              Text('Sources:', style: muted),
              if (story.sources.isEmpty)
                Text('none yet', style: TextStyle(color: theme.colorScheme.error))
              else ...[
                for (final s in shown)
                  TextButton(
                    key: ValueKey('source-${s.articleId}'),
                    onPressed: s.isWebLink ? () => openLink(s.url) : null,
                    child: Text(s.publisher),
                  ),
                if (more > 0) Text('+$more more', style: muted),
              ],
            ]),
          ],
        ),
      ),
    );
  }
}
