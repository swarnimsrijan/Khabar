import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config.dart';

/// Gateway HTTP client: JSON, bounded timeouts, errors mapped to [ApiException].
final dioProvider = Provider<Dio>((ref) {
  final dio = Dio(BaseOptions(
    baseUrl: AppConfig.apiBaseUrl,
    connectTimeout: const Duration(seconds: 5),
    receiveTimeout: const Duration(seconds: 10),
    sendTimeout: const Duration(seconds: 10),
    headers: {'Accept': 'application/json'},
    responseType: ResponseType.json,
  ));
  ref.onDispose(dio.close);
  return dio;
});

/// A failed API call, with a message fit for users and the gateway request id for support.
class ApiException implements Exception {
  ApiException(this.message, {this.status, this.requestId});

  final String message;
  final int? status;
  final String? requestId;

  factory ApiException.from(Object error) {
    if (error is ApiException) return error;
    if (error is DioException) {
      final status = error.response?.statusCode;
      final requestId = error.response?.headers.value('x-request-id');
      return switch (error.type) {
        DioExceptionType.connectionTimeout ||
        DioExceptionType.receiveTimeout ||
        DioExceptionType.sendTimeout =>
          ApiException('The server took too long to respond.'),
        DioExceptionType.badResponse => ApiException(_messageFor(status ?? 0), status: status, requestId: requestId),
        _ => ApiException('Could not reach the server.'),
      };
    }
    return ApiException('Something went wrong.');
  }

  static String _messageFor(int status) {
    if (status == 401 || status == 403) return 'You need to sign in to see this.';
    if (status == 404) return 'Not found.';
    if (status >= 500) return 'Something went wrong on our side. Please try again.';
    return 'Request failed ($status).';
  }

  @override
  String toString() => 'ApiException($status, $message, requestId: $requestId)';
}
