/// Where a story's screen lives. The id is escaped so it is always one path segment.
String storyLocation(String id) => '/stories/${Uri.encodeComponent(id)}';
