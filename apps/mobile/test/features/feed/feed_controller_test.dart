import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:khabar/core/api_client.dart';
import 'package:khabar/features/feed/feed_controller.dart';

import '../../helpers/fakes.dart';

void main() {
  late FakeAdapter adapter;
  late ProviderContainer container;

  setUp(() {
    adapter = FakeAdapter();
    container = ProviderContainer(overrides: [dioProvider.overrideWithValue(fakeDio(adapter))]);
  });
  tearDown(() => container.dispose());

  FeedController controller() => container.read(feedControllerProvider.notifier);
  FeedState state() => container.read(feedControllerProvider);

  test('appends pages by cursor and stops at the end', () async {
    adapter.reply(pageJson(['1', '2'], 'c1'));
    adapter.reply(pageJson(['3'], null));
    await controller().refresh();
    await controller().loadMore();
    expect(state().stories.map((s) => s.id), ['1', '2', '3']);
    expect(state().hasMore, isFalse);
    await controller().loadMore();
    expect(adapter.requests, hasLength(2));
    expect(adapter.requests[1].uri.queryParameters['cursor'], 'c1');
  });

  test('keeps a story once when it appears on two pages', () async {
    adapter.reply(pageJson(['1', '2'], 'c1'));
    adapter.reply(pageJson(['2', '3', '3'], null));
    await controller().refresh();
    await controller().loadMore();
    expect(state().stories.map((s) => s.id), ['1', '2', '3']);
  });

  test('shares one request between concurrent loads', () async {
    final gate = adapter.hold(pageJson(['1'], null));
    final a = controller().refresh();
    final b = controller().loadMore();
    final c = controller().refresh();
    expect(state().status, FeedStatus.loading);
    gate.complete();
    await Future.wait([a, b, c]);
    expect(adapter.requests, hasLength(1));
    expect(state().stories, hasLength(1));
  });

  test('keeps loaded stories and reports the error when a page fails', () async {
    adapter.reply(pageJson(['1'], 'c1'));
    adapter.reply({}, status: 500);
    await controller().refresh();
    await controller().loadMore();
    expect(state().status, FeedStatus.error);
    expect(state().error, contains('our side'));
    expect(state().stories.map((s) => s.id), ['1']);
  });

  test('refresh replaces the list', () async {
    adapter.reply(pageJson(['1'], 'c1'));
    adapter.reply(pageJson(['9'], null));
    await controller().refresh();
    await controller().refresh();
    expect(state().stories.map((s) => s.id), ['9']);
  });
}
