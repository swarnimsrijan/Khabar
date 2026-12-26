import 'package:material_ui/material_ui.dart';
import 'package:go_router/go_router.dart';

import '../features/feed/feed.dart';
import '../features/stories/stories.dart';

/// Each feature owns its screens; the router only maps paths to them.
final appRouter = GoRouter(
  routes: [
    GoRoute(path: '/', builder: (context, state) => const FeedScreen()),
    GoRoute(path: '/stories/:id', builder: (context, state) => StoryScreen(id: state.pathParameters['id']!)),
  ],
  errorBuilder: (context, state) => const NotFoundScreen(),
);

class NotFoundScreen extends StatelessWidget {
  const NotFoundScreen({super.key});

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Not found')),
    body: Center(
      child: TextButton(onPressed: () => context.go('/'), child: const Text('Back to your briefing')),
    ),
  );
}
