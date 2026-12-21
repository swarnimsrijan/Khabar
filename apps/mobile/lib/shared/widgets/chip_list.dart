import 'package:material_ui/material_ui.dart';

/// Compact chips for short labels such as topics. Renders nothing when empty.
class ChipList extends StatelessWidget {
  const ChipList(this.items, {super.key});

  final List<String> items;

  @override
  Widget build(BuildContext context) {
    if (items.isEmpty) return const SizedBox.shrink();
    return Wrap(
      spacing: 6,
      runSpacing: 6,
      children: [for (final item in items) Chip(label: Text(item), visualDensity: VisualDensity.compact)],
    );
  }
}
