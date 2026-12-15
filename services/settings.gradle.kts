rootProject.name = "khabar-services"

// Every directory with a build.gradle.kts is a module: services at the top
// level, shared libraries under libs/. Adding a service needs no edit here.
rootDir.walkTopDown()
	.maxDepth(2)
	.filter { it.isDirectory && it != rootDir && it.resolve("build.gradle.kts").isFile }
	.filterNot { it.name.startsWith(".") || it.name == "build" || it.name == "gradle" }
	.sorted()
	.forEach { include(it.relativeTo(rootDir).path.replace(java.io.File.separatorChar, ':')) }
