import 'package:material_ui/material_ui.dart';

import '../models.dart';

/// "Reported", "Analysis" or "Possible outcome": readers always see which one a story is.
class ClaimBadge extends StatelessWidget {
  const ClaimBadge(this.kind, {super.key});

  final ClaimKind kind;

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final color = switch (kind) {
      ClaimKind.fact => dark ? const Color(0xFF5CC78B) : const Color(0xFF1F6F43),
      ClaimKind.analysis => dark ? const Color(0xFF7AA7F0) : const Color(0xFF2459A8),
      ClaimKind.forecast => dark ? const Color(0xFFF0A05C) : const Color(0xFFA5530D),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(border: Border.all(color: color), borderRadius: BorderRadius.circular(999)),
      child: Text(kind.label, style: TextStyle(color: color, fontSize: 12, fontWeight: FontWeight.w600)),
    );
  }
}
