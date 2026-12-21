import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../shared/api/api_client.dart';
import '../../../shared/pagination/paginated_notifier.dart';
import '../../stories/stories.dart';

const feedPageSize = 20;

/// One page of the personalized feed.
typedef FeedPage = CursorPage<StorySummary>;

FeedPage parseFeedPage(Map<String, dynamic> json) => CursorPage.fromJson(json, StorySummary.fromJson);

final feedApiProvider = Provider<FeedApi>((ref) => FeedApi(ref.watch(dioProvider)));

class FeedApi {
  FeedApi(this._dio);

  final Dio _dio;

  Future<FeedPage> fetch(String? cursor) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>(
        '/v1/feed',
        queryParameters: {'limit': feedPageSize, 'cursor': ?cursor},
      );
      return parseFeedPage(response.data ?? const {});
    } catch (e) {
      throw ApiException.from(e);
    }
  }
}
