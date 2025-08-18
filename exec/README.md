# VIMS 프로젝트 README

본 문서는 GitLab 소스 클론 이후 **빌드 및 배포**, **외부 서비스 설정**, **DB 덤프 관리**, **시연 시나리오** 등을 정리하여 누구나 프로젝트를 재현 가능하도록 작성되었습니다.

---

## 1. GitLab 소스 클론 이후 빌드 및 배포 문서

### 1-1. 사용 기술 스택 및 버전
- **JVM / WAS**
  - JDK: Temurin 17
  - Spring Boot 3.x (Gradle 기반 빌드)
  - 내장 Tomcat WAS
- **Python**
  - FastAPI (Uvicorn)
  - Celery Worker / Beat
- **DB / Cache**
  - MySQL 8.0
  - Redis (port 6380)
- **스토리지**
  - AWS S3 (운영)
  - MinIO (로컬 개발 시 S3 대체)
- **배포**
  - Docker + Docker Compose
  - Nginx (운영 배포 시 리버스 프록시)
- **IDE**
  - IntelliJ IDEA / Eclipse (Java)
  - VS Code / PyCharm (Python)

---

### 1-2. 환경 변수

운영 환경 기준 `.env.prod` 형식 예시:

```bash
ENV_FILE=.env.prod

# DB
SPRING_DATASOURCE_URL=
SPRING_DATASOURCE_USERNAME=
SPRING_DATASOURCE_PASSWORD=

# MYSQL
MYSQL_ROOT_PASSWORD=
MYSQL_PASSWORD=
MYSQL_DATABASE=
MYSQL_USER=
TZ=

# Google OAuth
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
GOOGLE_REDIRECT_URI=

# LiveKit
LIVEKIT_API_KEY=
LIVEKIT_API_SECRET=
LIVEKIT_BASE_URL=

# JWT
JWT_SECRET=

# AWS S3
AWS_ACCESS_KEY=
AWS_SECRET_KEY=
AWS_BUCKET_NAME=
AWS_REGION=

# MINIO
MINIO_ACCESS_KEY=
MINIO_SECRET_KEY=

# CloudFront Signer
CDN_DOMAIN=
CDN_KEY_PAIR_ID=
CF_PRIVATE_KEY_PATH=

# FastAPI URL
FAST_API_URL=


# 0) 저장소 클론
git clone <REPO_URL>
cd <REPO_DIR>

# 1) 환경 파일 준비
cp .env.prod.example .env.prod
cp fastapi/.env.example fastapi/.env
mkdir -p /var/local/vims/audio
mkdir -p secrets
# secrets/cf-private-pkcs8.pem 파일 준비 (PKCS#8 형식)

# 2) 빌드 및 실행
docker compose up -d --build

# 3) 로그 확인
docker compose logs -f vims-app


# DB 덤프 파일 최신본
# 수동 복원
docker exec -i $(docker compose ps -q mysql) \
  mysql -u vims -pvimspass vims < db/dump/latest.sql

# 덤프 생성
docker exec -i $(docker compose ps -q mysql) \
  mysqldump -u vims -pvimspass vims > db/dump/$(date +%Y%m%d)_vims.sql

4. 시연 시나리오
4-1. 로그인

사이트 접속 → [로그인] 버튼

Google 로그인 성공 → 사용자 프로필 표시

4-2. 강의장 생성

"강의장 생성" 버튼 클릭

제목, 인원 입력 후 생성

roomCode 발급 확인

4-3. 참가 및 화상 기능

다른 사용자 브라우저에서 동일 roomCode로 입장

오디오/비디오 정상 송수신 확인

음소거/강퇴 기능 확인

4-4. 녹화 기능

[녹화 시작] → 일정 시간 후 [녹화 종료]

CloudFront Signed URL을 통해 재생 확인

4-5. 채팅 기능

전체 채팅 / DM 전송

알림 동작 확인