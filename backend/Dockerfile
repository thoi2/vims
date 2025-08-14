# =========================
# 1) Build stage (Gradle)
# =========================
FROM gradle:8.5-jdk17 AS builder

WORKDIR /app

# Gradle 캐싱 최적화
COPY build.gradle.kts settings.gradle.kts ./
COPY gradle gradle
RUN gradle dependencies --no-daemon

# 소스 복사 & 빌드
COPY src src
RUN gradle build --no-daemon -x test

# =========================
# 2) Runtime stage (JRE)
# =========================
FROM eclipse-temurin:17-jre

WORKDIR /app

# 보안상 non-root 사용자
RUN addgroup --system spring && adduser --system --ingroup spring spring

# ---- ffmpeg + curl 설치 (중요) ----
# - ffmpeg: 오디오 추출용
# - curl  : 헬스체크용 (Actuator ping)
RUN apt-get update \
 && apt-get install -y --no-install-recommends ffmpeg curl \
 && rm -rf /var/lib/apt/lists/*

# 빌드 산출물 복사
COPY --from=builder /app/build/libs/*.jar /app/app.jar

# 권한 설정
RUN chown spring:spring /app/app.jar
USER spring:spring

# 헬스체크 (liveness 사용)
HEALTHCHECK --interval=30s --timeout=3s --start-period=15s --retries=3 \
  CMD curl -fsS http://127.0.0.1:8081/actuator/health/liveness | grep -q '"status":"UP"' || exit 1

# 컨테이너 포트
EXPOSE 8081

# 실행
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
