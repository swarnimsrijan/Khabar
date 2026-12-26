// Shared build settings for every Khabar service and library.
plugins {
	id("org.springframework.boot") version "4.2.0" apply false
	id("io.spring.dependency-management") version "1.1.7" apply false
}

val springCloudVersion = "2026.0.0" // release train for Spring Boot 4.2

subprojects {
	group = "com.khabar"
	version = "0.0.1-SNAPSHOT"

	apply(plugin = "java")
	apply(plugin = "io.spring.dependency-management")

	repositories {
		mavenCentral()
	}

	extensions.configure<JavaPluginExtension> {
		toolchain {
			languageVersion = JavaLanguageVersion.of(21)
		}
	}

	extensions.configure<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension> {
		imports {
			mavenBom("org.springframework.boot:spring-boot-dependencies:4.2.0")
			mavenBom("org.springframework.cloud:spring-cloud-dependencies:$springCloudVersion")
		}
	}

	tasks.withType<JavaCompile> {
		options.compilerArgs.add("-parameters")
	}

	tasks.withType<Test> {
		useJUnitPlatform()
		// Tests are self-contained: no .env, random management ports.
		environment("MANAGEMENT_PORT", "0")
		// No config server in unit tests (integration tests start a real one).
		environment("KHABAR_CONFIG_FAIL_FAST", "false")
		// Colima: Ryuk must mount the socket at its path inside the VM.
		if (System.getenv("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE") == null) {
			environment("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE", "/var/run/docker.sock")
		}
	}

	// Every Spring Boot app runs from its own directory but reads the shared .env.
	plugins.withId("org.springframework.boot") {
		tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
			workingDir = rootProject.projectDir
		}
	}
}
