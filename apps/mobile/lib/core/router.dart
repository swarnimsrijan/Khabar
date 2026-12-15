import 'package:material_ui/material_ui.dart';
import 'package:go_router/go_router.dart';

import '../features/feed/feed_screen.dart';

final appRouter = GoRouter(
  routes: [
    GoRoute(path: '/', builder: (context, state) => const FeedScreen()),
  ],
  errorBuilder: (context, state) => Scaffold(
    appBar: AppBar(title: const Text('Not found')),
    body: Center(
      child: TextButton(onPressed: () => context.go('/'), child: const Text('Back to your briefing')),
    ),
  ),
);
