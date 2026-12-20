plugins {
	java
	id("org.springframework.boot") version "4.2.1"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "ivan.zelezinski"
version = "0.0.1-SNAPSHOT"
description = "Web service that converts images to ASCII art"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1")
	implementation("com.twelvemonkeys.imageio:imageio-jpeg:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-bmp:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-tiff:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-webp:3.15.3")
	implementation("com.twelvemonkeys.servlet:servlet:3.15.3:jakarta")
	developmentOnly("org.springframework.boot:spring-boot-devtools")
	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-thymeleaf-test")
	testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
	useJUnitPlatform()
}
