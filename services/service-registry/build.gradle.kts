plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":libs:platform"))
	implementation("org.springframework.cloud:spring-cloud-starter-netflix-eureka-server")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	runtimeOnly("io.micrometer:micrometer-registry-prometheus")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testImplementation("org.springframework.boot:spring-boot-starter-restclient")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
