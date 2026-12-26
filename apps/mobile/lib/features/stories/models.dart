/// Reported fact, the system's analysis, or a forecast. Always shown to the reader.
enum ClaimKind {
  fact('Reported'),
  analysis('Analysis'),
  forecast('Possible outcome');

  const ClaimKind(this.label);
  final String label;

  /// Unknown values are shown as analysis, never as fact.
  static ClaimKind parse(Object? value) =>
      ClaimKind.values.firstWhere((k) => k.name == value, orElse: () => ClaimKind.analysis);
}

class SourceRef {
  const SourceRef({required this.articleId, required this.publisher, required this.title, required this.url, required this.publishedAt});

  final String articleId;
  final String publisher;
  final String title;
  final Uri url;
  final DateTime publishedAt;

  factory SourceRef.fromJson(Map<String, dynamic> json) => SourceRef(
        articleId: json['articleId'] as String,
        publisher: json['publisher'] as String,
        title: json['title'] as String? ?? '',
        url: Uri.parse(json['url'] as String),
        publishedAt: DateTime.parse(json['publishedAt'] as String),
      );

  /// Only web links are opened; anything else (javascript:, file:, ...) is ignored.
  bool get isWebLink => url.isScheme('https') || url.isScheme('http');
}

class StorySummary {
  const StorySummary({
    required this.id,
    required this.headline,
    required this.summary,
    required this.kind,
    required this.topics,
    required this.eventAt,
    required this.updatedAt,
    required this.sources,
  });

  final String id;
  final String headline;
  final String summary;
  final ClaimKind kind;
  final List<String> topics;

  /// When the event happened, which can differ from when it was published.
  final DateTime? eventAt;
  final DateTime updatedAt;
  final List<SourceRef> sources;

  factory StorySummary.fromJson(Map<String, dynamic> json) => StorySummary(
        id: json['id'] as String,
        headline: json['headline'] as String,
        summary: json['summary'] as String? ?? '',
        kind: ClaimKind.parse(json['kind']),
        topics: [for (final t in (json['topics'] as List? ?? const [])) t as String],
        eventAt: json['eventAt'] == null ? null : DateTime.parse(json['eventAt'] as String),
        updatedAt: DateTime.parse(json['updatedAt'] as String),
        sources: [for (final s in (json['sources'] as List? ?? const [])) SourceRef.fromJson(s as Map<String, dynamic>)],
      );
}


/// A statement in a story and the sources (article ids) that support it.
class Claim {
  const Claim({required this.text, required this.kind, required this.sourceIds});

  final String text;
  final ClaimKind kind;
  final List<String> sourceIds;

  factory Claim.fromJson(Map<String, dynamic> json) => Claim(
        text: json['text'] as String? ?? '',
        kind: ClaimKind.parse(json['kind']),
        sourceIds: [for (final s in (json['sourceIds'] as List? ?? const [])) s as String],
      );
}

/// Everything the story screen shows.
class StoryDetail {
  const StoryDetail({required this.story, required this.language, required this.claims, required this.related});

  final StorySummary story;
  final String? language;
  final List<Claim> claims;

  /// Other coverage of the same event.
  final List<StorySummary> related;

  factory StoryDetail.fromJson(Map<String, dynamic> json) => StoryDetail(
        story: StorySummary.fromJson(json),
        language: json['language'] as String?,
        claims: [for (final c in (json['claims'] as List? ?? const [])) Claim.fromJson(c as Map<String, dynamic>)],
        related: [
          for (final r in (json['related'] as List? ?? const [])) StorySummary.fromJson(r as Map<String, dynamic>),
        ],
      );

  /// The sources a claim cites, in the claim's order; unknown ids are skipped.
  List<SourceRef> citationsOf(Claim claim) {
    final byId = {for (final s in story.sources) s.articleId: s};
    return [for (final id in claim.sourceIds) ?byId[id]];
  }
}
