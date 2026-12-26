import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../shared/api/api_client.dart';
import '../models.dart';

final storyApiProvider = Provider<StoryApi>((ref) => StoryApi(ref.watch(dioProvider)));

/// One story, loaded when its screen opens and dropped when it closes. Failures are
/// shown with a "Try again" button instead of being retried in the background.
final storyProvider = FutureProvider.autoDispose.family<StoryDetail, String>(
  (ref, id) => ref.watch(storyApiProvider).fetch(id),
  retry: (_, _) => null,
);

class StoryApi {
  StoryApi(this._dio);

  final Dio _dio;

  Future<StoryDetail> fetch(String id) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>('/v1/stories/${Uri.encodeComponent(id)}');
      return StoryDetail.fromJson(response.data ?? const {});
    } catch (e) {
      throw ApiException.from(e);
    }
  }
}
