import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/features/feed/feed.dart';
import 'package:khabar/shared/api/api_client.dart';

import '../../helpers/fakes.dart';

void main() {
  late FakeAdapter adapter;
  late FeedApi api;

  setUp(() {
    adapter = FakeAdapter();
    api = FeedApi(fakeDio(adapter));
  });

  test('sends page size and cursor', () async {
    adapter.reply(pageJson(['1'], null));
    adapter.reply(pageJson(['2'], null));
    await api.fetch(null);
    await api.fetch('abc==');
    expect(adapter.requests[0].uri.toString(), 'http://gateway.test/v1/feed?limit=20');
    expect(adapter.requests[1].uri.queryParameters, {'limit': '20', 'cursor': 'abc=='});
  });

  test('maps HTTP errors and keeps the request id', () async {
    adapter.reply({}, status: 503, requestId: 'req-abcdef12');
    final error = await api.fetch(null).then<Object?>((_) => null, onError: (Object e) => e);
    expect(error, isA<ApiException>());
    error as ApiException;
    expect(error.status, 503);
    expect(error.requestId, 'req-abcdef12');
    expect(error.message, contains('our side'));
  });

  test('asks the user to sign in on 401/403', () async {
    adapter.reply({}, status: 403);
    expect(api.fetch(null), throwsA(isA<ApiException>().having((e) => e.message, 'message', contains('sign in'))));
  });

  test('reports timeouts and network failures plainly', () async {
    adapter.fail(DioExceptionType.receiveTimeout);
    adapter.fail(DioExceptionType.connectionError);
    expect(api.fetch(null), throwsA(isA<ApiException>().having((e) => e.message, 'message', contains('too long'))));
    await Future<void>.delayed(Duration.zero);
    expect(api.fetch(null), throwsA(isA<ApiException>().having((e) => e.message, 'message', contains('Could not reach'))));
  });
}
