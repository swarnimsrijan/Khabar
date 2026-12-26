import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../shared/api/api_client.dart';
import '../../shared/widgets/widgets.dart';
import 'data/story_api.dart';
import 'models.dart';
import 'routes.dart';
import 'widgets/claim_badge.dart';
import 'widgets/source_list.dart';
import 'widgets/story_meta.dart';

class StoryScreen extends ConsumerWidget {
  const StoryScreen({super.key, required this.id, this.openLink = openInBrowser});

  final String id;
  final LinkOpener openLink;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final story = ref.watch(storyProvider(id));
    return Scaffold(
      appBar: AppBar(title: const Text('Story')),
      body: switch (story) {
        AsyncData(:final value) => _StoryBody(detail: value, openLink: openLink),
        AsyncError(:final error) => _StoryError(
          error: ApiException.from(error),
          onRetry: () => ref.invalidate(storyProvider(id)),
        ),
        _ => const ListLoading(),
      },
    );
  }
}

class _StoryError extends StatelessWidget {
  const _StoryError({required this.error, required this.onRetry});

  final ApiException error;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    if (error.status == 404) {
      return const EmptyMessage('This story is not available. It may have been removed.');
    }
    return ListView(
      children: [ErrorBanner(message: error.message, onRetry: onRetry)],
    );
  }
}

class _StoryBody extends StatelessWidget {
  const _StoryBody({required this.detail, required this.openLink});

  final StoryDetail detail;
  final LinkOpener openLink;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final story = detail.story;
    final muted = theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    Widget heading(String text) => Padding(
      padding: const EdgeInsets.only(top: 24, bottom: 8),
      child: Text(text, style: theme.textTheme.titleSmall),
    );

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        StoryMeta(story),
        const SizedBox(height: 8),
        Semantics(header: true, child: Text(story.headline, style: theme.textTheme.headlineSmall)),
        if (story.topics.isNotEmpty) ...[const SizedBox(height: 8), ChipList(story.topics)],
        if (detail.claims.isEmpty) ...[
          const SizedBox(height: 12),
          Text(story.summary),
        ] else ...[
          heading('What we know'),
          for (final claim in detail.claims)
            Card(
              key: const ValueKey('claim'),
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    ClaimBadge(claim.kind),
                    const SizedBox(height: 6),
                    Text(claim.text),
                    const SizedBox(height: 6),
                    SourceList(detail.citationsOf(claim), max: claim.sourceIds.length, openLink: openLink),
                  ],
                ),
              ),
            ),
        ],
        heading('All sources'),
        for (final s in story.sources)
          ListTile(
            key: ValueKey('all-source-${s.articleId}'),
            contentPadding: EdgeInsets.zero,
            title: Text(s.title.isEmpty ? s.publisher : s.title),
            subtitle: Text(s.publisher, style: muted),
            trailing: s.isWebLink ? const Icon(Icons.open_in_new, size: 18) : null,
            onTap: s.isWebLink ? () => openLink(s.url) : null,
          ),
        if (detail.related.isNotEmpty) ...[
          heading('Related coverage'),
          for (final r in detail.related)
            ListTile(
              key: ValueKey('related-${r.id}'),
              contentPadding: EdgeInsets.zero,
              title: Text(r.headline),
              subtitle: r.sources.isEmpty ? null : Text(r.sources.first.publisher, style: muted),
              onTap: () => context.push(storyLocation(r.id)),
            ),
        ],
      ],
    );
  }
}
