import 'package:material_ui/material_ui.dart';

import '../../../shared/format/dates.dart';
import '../models.dart';
import 'claim_badge.dart';

/// Claim label, then when it happened (if known) and when we last updated it.
class StoryMeta extends StatelessWidget {
  const StoryMeta(this.story, {super.key});

  final StorySummary story;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final muted = theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    return Wrap(
      spacing: 12,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        ClaimBadge(story.kind),
        if (story.eventAt != null) Text('Happened ${formatDate(story.eventAt!)}', style: muted),
        Text('Updated ${formatDate(story.updatedAt)}', style: muted),
      ],
    );
  }
}
