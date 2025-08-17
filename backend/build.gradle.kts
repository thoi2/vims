plugins {
	java
	id("org.springframework.boot") version "3.5.3"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.vims"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(17)
	}
}

configurations {
	compileOnly {
		extendsFrom(configurations.annotationProcessor.get())
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-web")
	implementation("org.springframework.boot:spring-boot-starter-webflux")
	implementation("org.springframework.boot:spring-boot-starter-websocket")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-data-redis")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-validation")

	// Actuator (Dockerfile의 /actuator/health 헬스체크용)
    implementation("org.springframework.boot:spring-boot-starter-actuator")
	
	// 이메일 전송
	implementation("org.springframework.boot:spring-boot-starter-mail")

	// WebRTC 시그널링용 JSON 처리
	implementation("com.fasterxml.jackson.core:jackson-databind")

	// ✅ Gson (Kurento 의존성 해결)
	implementation("com.google.code.gson:gson:2.8.9")

	// WebSocket STOMP 지원
	implementation("org.springframework:spring-messaging")

	// DB

	implementation("mysql:mysql-connector-java:8.0.33")

	// JWT 토큰 처리
	implementation("io.jsonwebtoken:jjwt-api:0.12.3")
	runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.3")
	runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.3")

	// AWS S3 파일 업로드
	implementation("com.amazonaws:aws-java-sdk-s3:1.12.261")
	implementation("com.amazonaws:aws-java-sdk-cloudfront:1.12.769")
	implementation("commons-io:commons-io:2.11.0")
	implementation(platform("software.amazon.awssdk:bom:2.25.66"))
    implementation("software.amazon.awssdk:s3")

	// 썸네일러 이미지 리사이징 라이브러리 추가
	implementation("net.coobird:thumbnailator:0.4.14")

	// Lombok
	compileOnly("org.projectlombok:lombok")
	annotationProcessor("org.projectlombok:lombok")

	// Test
	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")

	// Jakarta Annotations
    implementation("jakarta.annotation:jakarta.annotation-api")

	// LiveKit Java/Kotlin SDK — egress 권한(RoomRecord 등) 포함된 최신 버전 권장
    implementation("io.livekit:livekit-server:0.10.0")

    // Kotlin stdlib (SDK가 Kotlin이라 필요)
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
}

tasks.withType<Test> {
	useJUnitPlatform()
}
