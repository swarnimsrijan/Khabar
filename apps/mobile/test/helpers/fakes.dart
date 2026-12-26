import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';

/// Answers Dio requests from a queue of handlers; records every request.
class FakeAdapter implements HttpClientAdapter {
  final requests = <RequestOptions>[];
  final _handlers = <Future<ResponseBody> Function(RequestOptions)>[];

  void reply(Object? json, {int status = 200, String requestId = 'req-test-0001'}) {
    _handlers.add((_) async => ResponseBody.fromString(jsonEncode(json), status, headers: {
          Headers.contentTypeHeader: ['application/json'],
          'x-request-id': [requestId],
        }));
  }

  /// Holds the response until [Completer.complete] is called.
  Completer<void> hold(Object? json) {
    final gate = Completer<void>();
    _handlers.add((_) async {
      await gate.future;
      return ResponseBody.fromString(jsonEncode(json), 200, headers: {
        Headers.contentTypeHeader: ['application/json'],
      });
    });
    return gate;
  }

  void fail(DioExceptionType type) {
    _handlers.add((options) async => throw DioException(requestOptions: options, type: type));
  }

  @override
  Future<ResponseBody> fetch(RequestOptions options, Stream<Uint8List>? requestStream, Future<void>? cancelFuture) {
    requests.add(options);
    if (_handlers.isEmpty) throw StateError('No fake response queued for ${options.uri}');
    return _handlers.removeAt(0)(options);
  }

  @override
  void close({bool force = false}) {}
}

Dio fakeDio(FakeAdapter adapter) => Dio(BaseOptions(baseUrl: 'http://gateway.test'))..httpClientAdapter = adapter;

Map<String, dynamic> storyJson(String id, {String kind = 'fact', List<Map<String, dynamic>>? sources}) => {
      'id': id,
      'headline': 'Headline $id',
      'summary': 'Summary $id',
      'kind': kind,
      'topics': ['AI infrastructure'],
      'eventAt': '2026-12-10T09:00:00Z',
      'updatedAt': '2026-12-11T09:00:00Z',
      'sources': sources ??
          [
            {
              'articleId': 'a-$id',
              'publisher': 'Example Times',
              'title': 'Original report',
              'url': 'https://news.example.com/a',
              'publishedAt': '2026-12-10T10:00:00Z',
            },
          ],
    };

Map<String, dynamic> pageJson(List<String> ids, String? next) => {
      'items': [for (final id in ids) storyJson(id)],
      'nextCursor': next,
    };

Map<String, dynamic> storyDetailJson(String id) => {
      ...storyJson(id),
      'language': 'en',
      'claims': [
        {
          'text': 'Claim $id',
          'kind': 'fact',
          'sourceIds': ['a-$id', 'unknown'],
        },
      ],
      'related': [
        {...storyJson('$id-r'), 'headline': 'Related $id'},
      ],
    };
