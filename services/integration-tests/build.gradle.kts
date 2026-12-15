// End-to-end tests: start the real boot jars of every service as separate
// processes (random ports, Testcontainers for Postgres and Valkey) and test
// them together through the gateway. Run with `./gradlew integrationTest`;
// `./gradlew check` includes it.
plugins {
	java
}

val services = listOf("service-registry", "config-server", "article-service", "api-gateway")
services.forEach { evaluationDependsOn(":$it") }

val integrationTest: SourceSet by sourceSets.creating

configurations[integrationTest.implementationConfigurationName].extendsFrom(configurations.testImplementation.get())
configurations[integrationTest.runtimeOnlyConfigurationName].extendsFrom(configurations.testRuntimeOnly.get())

dependencies {
	testImplementation(platform("org.junit:junit-bom"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testImplementation("org.assertj:assertj-core")
	testImplementation("org.awaitility:awaitility")
	testImplementation("org.testcontainers:testcontainers")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testImplementation("tools.jackson.core:jackson-databind")
	testImplementation("org.postgresql:postgresql")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testRuntimeOnly("org.slf4j:slf4j-simple")
}


val integrationTestTask = tasks.register<Test>("integrationTest") {
	description = "Starts all services from their boot jars and tests them together."
	group = "verification"
	testClassesDirs = integrationTest.output.classesDirs
	classpath = integrationTest.runtimeClasspath
	useJUnitPlatform()
	shouldRunAfter(tasks.test)
	services.forEach { name ->
		val bootJar = project(":$name").tasks.named<org.gradle.jvm.tasks.Jar>("bootJar")
		dependsOn(bootJar)
		inputs.files(bootJar)
		systemProperty("khabar.jar.$name", bootJar.get().archiveFile.get().asFile.absolutePath)
	}
	systemProperty("khabar.logs", layout.buildDirectory.dir("service-logs").get().asFile.absolutePath)
	val serviceJava = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
	systemProperty("khabar.java", serviceJava.get().executablePath.asFile.absolutePath)
}

tasks.named("check") {
	dependsOn(integrationTestTask)
}
