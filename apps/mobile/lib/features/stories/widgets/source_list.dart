import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../models.dart';

typedef LinkOpener = Future<bool> Function(Uri url);

Future<bool> openInBrowser(Uri url) => launchUrl(url, mode: LaunchMode.externalApplication);

/// The first [max] sources as links, "+N more" for the rest, or "none yet".
/// Only http(s) links can be opened.
class SourceList extends StatelessWidget {
  const SourceList(this.sources, {super.key, this.max = 3, this.openLink = openInBrowser});

  final List<SourceRef> sources;
  final int max;
  final LinkOpener openLink;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final muted = theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.onSurfaceVariant);
    final shown = sources.take(max).toList();
    final more = sources.length - shown.length;
    return Wrap(
      spacing: 8,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        Text('Sources:', style: muted),
        if (sources.isEmpty)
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
      ],
    );
  }
}
