import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api_client.dart';
import 'models.dart';

const feedPageSize = 20;

final feedApiProvider = Provider<FeedApi>((ref) => FeedApi(ref.watch(dioProvider)));

class FeedApi {
  FeedApi(this._dio);

  final Dio _dio;

  Future<FeedPage> fetch(String? cursor) async {
    try {
      final response = await _dio.get<Map<String, dynamic>>('/v1/feed', queryParameters: {
        'limit': feedPageSize,
        'cursor': ?cursor,
      });
      return FeedPage.fromJson(response.data ?? const {});
    } catch (e) {
      throw ApiException.from(e);
    }
  }
}
