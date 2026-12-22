import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
	java
	id("org.springframework.boot") version "4.2.1"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "ivan.zelezinski"
version = "1.0.1"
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
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-kafka")
	implementation("com.twelvemonkeys.common:common-image:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-jpeg:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-bmp:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-tiff:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-webp:3.15.3")
	implementation("com.twelvemonkeys.contrib:contrib:3.15.3")
	implementation("com.twelvemonkeys.servlet:servlet:3.15.3:jakarta")
	implementation("com.soberlemur:sober-imageio-webp:1.0.0")
	implementation("io.github.ghosthack:libheif-ffm:1.23.1-0.1.0")
	runtimeOnly("io.github.ghosthack:libheif-ffm-natives:1.23.1-0.1.0:windows-x64")
	runtimeOnly("io.github.ghosthack:libheif-ffm-natives:1.23.1-0.1.0:linux-x64")
	runtimeOnly("io.github.ghosthack:libheif-ffm-natives:1.23.1-0.1.0:macos-arm64")
	implementation("org.apache.xmlgraphics:batik-transcoder:1.20")
	developmentOnly("org.springframework.boot:spring-boot-devtools")
	testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-kafka-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
	useJUnitPlatform()
	jvmArgs("--enable-native-access=ALL-UNNAMED")
}

tasks.named<BootRun>("bootRun") {
	systemProperty("server.address", "127.0.0.1")
	jvmArgs("--enable-native-access=ALL-UNNAMED")
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
	manifest {
		attributes("Enable-Native-Access" to "ALL-UNNAMED")
	}
}
