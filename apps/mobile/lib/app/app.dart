import 'package:material_ui/material_ui.dart';

import 'router.dart';
import 'theme.dart';

class KhabarApp extends StatelessWidget {
  const KhabarApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp.router(
    title: 'Khabar',
    debugShowCheckedModeBanner: false,
    theme: lightTheme,
    darkTheme: darkTheme,
    routerConfig: appRouter,
  );
}
