VIMS - Video Conference & LMS Platform
Video Conference System with Integrated Management & Summary

WebRTC 기반 화상 강의와 LMS(Learning Management System)를 통합한 온라인 교육 플랫폼입니다.

📋 목차
프로젝트 개요

주요 기능

기술 스택

시스템 아키텍처

환경 설정

설치 및 실행

서비스 구성

트러블슈팅

프로젝트 개요
🎯 프로젝트 목적
VIMS는 기존 화상 강의 플랫폼의 불편함을 해소하고, LMS 기능을 통합하여 강사와 수강생 모두에게 최적화된 온라인 교육 환경을 제공합니다.

해결하고자 하는 Pain Points
강의 일정 관리의 어려움

실시간 소통 및 강의 제어 기능 부족

반복 수강 및 다시보기 제공 불가

강의 요약 서비스 부재

외부 LMS 연동의 복잡성

🏆 핵심 가치
화상 강의 + LMS = VIMS

실시간 화상 강의와 학습 관리 시스템을 하나의 플랫폼에서 제공하여, 교육 효율성을 극대화합니다.

주요 기능
1️⃣ 실시간 화상 강의
WebRTC 기반 30인 동시 접속 지원

다양한 레이아웃 제공: 기본, 역순, 집중, 가로 레이아웃

화면 공유 기능: Chrome 브라우저의 공유 중단 버튼 이슈 해결 (1초 간격 상태 체크 + 3회 연속 종료 확인)

강의 녹화 및 자동 저장

2️⃣ 강의 관리 (LMS)
Course 생성 및 관리: 강의 커리큘럼 구성

일정 관리: 강의 스케줄링 및 알림

수강생 관리: 출석 체크, 진도율 확인

라이브러리: 녹화 강의 다시보기 및 댓글 기능

3️⃣ 실시간 채팅 및 강의 제어
실시간 채팅: WebSocket 기반 양방향 소통

강사 권한 기능:

강제 퇴장

수강생 카메라 끄기

수강생 음소거

4️⃣ AI 기반 강의 요약
자동 STT(Speech-to-Text): 음성 파일에서 텍스트 추출

OpenAI 기반 강의 요약 생성

비동기 처리 구조: Celery + Redis를 활용한 백그라운드 작업

자동 재시도 메커니즘: 지수 백오프 방식, 최대 3회 재시도

일일 배치 작업: 자정에 실패한 요약 작업 재처리

AI 요약 처리 흐름
강의 녹화 및 음성 파일 추출

Spring Boot → FastAPI 요약 요청 (HTTP POST)

FastAPI: 요청을 Pending 상태로 DB 저장 후 202 응답

Celery Worker: STT 및 OpenAI 요약 작업 수행

성공 시 Done 상태로 업데이트 / 실패 시 재시도 (최대 3회)

3회 실패 시 Error 상태로 저장

강의 페이지 접속 시 DB에서 요약 내용 표시

기술 스택
Backend
Spring Boot 3.x (Java 21)

Spring WebFlux (비동기 처리)

Spring Security + JWT (인증/인가)

WebSocket (실시간 통신)

R2DBC (비차단 데이터베이스 접근)

AI/ML
FastAPI (Python)

Celery (비동기 작업 큐)

OpenAI API (GPT 기반 요약)

Whisper STT (음성-텍스트 변환)

WebRTC
LiveKit (미디어 서버)

STUN/TURN 서버 지원

Database & Cache
MySQL 8.0

Redis (세션 관리, Celery 브로커)

Storage
AWS S3 (녹화 파일 저장)

MinIO (로컬 오브젝트 스토리지)

CloudFront (CDN, 서명된 URL 제공)

DevOps
Docker + Docker Compose

Nginx (리버스 프록시)

시스템 아키텍처
text
┌─────────────┐
│   Users     │
└──────┬──────┘
       │
       ▼
┌─────────────────────────────────┐
│         Nginx (80)              │
└──────┬──────────────────────────┘
       │
       ├──────► Spring Boot (8081)
       │        - REST API
       │        - WebSocket
       │        - JWT Auth
       │
       └──────► FastAPI (8000)
                - AI 요약 요청
                - Celery Task 관리
                
┌─────────────────────────────────┐
│       Background Workers        │
├─────────────────────────────────┤
│ Celery Worker (4 concurrency)   │
│  - STT 처리                     │
│  - OpenAI 요약 생성              │
│                                 │
│ Celery Beat                     │
│  - 자정 재시도 배치               │
└─────────────────────────────────┘

┌─────────────────────────────────┐
│       Data Layer                │
├─────────────────────────────────┤
│ MySQL (3306)                    │
│ Redis (6380)                    │
│ MinIO (9000)                    │
│ AWS S3 + CloudFront             │
└─────────────────────────────────┘

┌─────────────────────────────────┐
│       Media Server              │
├─────────────────────────────────┤
│ LiveKit (WebRTC)                │
└─────────────────────────────────┘
환경 설정
필수 요구사항
Docker 20.10+

Docker Compose 2.0+

8GB 이상 RAM 권장 (미디어 서버)

환경 변수 파일 (.env.dev)
bash
# Database
SPRING_DATASOURCE_USERNAME=
SPRING_DATASOURCE_PASSWORD=

# Redis
SPRING_DATA_REDIS_HOST=
SPRING_DATA_REDIS_PORT=

# Google OAuth2
GOOGLE_CLIENT_ID=your_client_id
GOOGLE_CLIENT_SECRET=your_client_secret
GOOGLE_REDIRECT_URI=http://localhost:8081/login/oauth2/code/google

# LiveKit
LIVEKIT_API_KEY=your_livekit_key
LIVEKIT_API_SECRET=your_livekit_secret
LIVEKIT_BASE_URL=ws://livekit-server:7880

# JWT
JWT_SECRET=your_jwt_secret_key

# AWS S3
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_BUCKET_NAME=your_bucket
AWS_REGION=us-east-1

# CloudFront
CDN_DOMAIN=www.vims502.shop
CDN_KEY_PAIR_ID=your_keypair_id

# MinIO (Local Development)
MINIO_ENDPOINT=http://host.docker.internal:9000
MINIO_ACCESS_KEY=
MINIO_SECRET_KEY=
MINIO_BUCKET_NAME=openvidu-appdata

# FastAPI
FAST_API_URL=http://fastapi:8000

# Local Audio Storage
AUDIO_LOCAL_DIR=/var/local/vims/audio
포트 매핑
서비스	포트	용도
Nginx	80	웹 서버
Spring Boot	8081	백엔드 API
FastAPI	8000	AI 요약 API
MySQL	3306	데이터베이스
Redis	6380	캐시 & 메시지 브로커
MinIO	9000	로컬 스토리지
설치 및 실행
1️⃣ 저장소 클론
bash
git clone https://your-repo-url/BE-VIMS.git
cd BE-VIMS
2️⃣ 환경 변수 설정
bash
# .env.dev 파일 생성 및 편집
cp .env.example .env.dev
nano .env.dev
3️⃣ CloudFront 인증서 배치
bash
# PKCS8 형식의 CloudFront Private Key 배치
mkdir -p secrets
cp /path/to/your/cf-private-pkcs8.pem secrets/
chmod 600 secrets/cf-private-pkcs8.pem
4️⃣ 호스트 오디오 디렉터리 생성
bash
# vims-app과 fastapi가 공유할 오디오 저장 경로
sudo mkdir -p /var/local/vims/audio
sudo chown 100:101 /var/local/vims/audio
5️⃣ Docker Compose 실행
bash
# 전체 서비스 빌드 및 시작
docker-compose up --build -d

# 로그 확인
docker-compose logs -f

# 특정 서비스 로그 확인
docker-compose logs -f vims-app
docker-compose logs -f fastapi
docker-compose logs -f celery_worker
6️⃣ 서비스 상태 확인
bash
# 컨테이너 상태 확인
docker-compose ps

# MySQL 헬스체크 확인
docker-compose exec mysql mysqladmin ping -h localhost -u root -prootpass
서비스 구성
🔹 vims-app (Spring Boot)
역할: REST API, WebSocket, 인증/인가

빌드: backend/Dockerfile

의존성: MySQL, Redis

볼륨: /var/local/vims/audio (오디오 파일 공유)

🔹 fastapi
역할: AI 요약 API, Celery Task 등록

포트: 8000

의존성: MySQL, Redis

볼륨: /var/local/vims/audio (vims-app과 공유)

🔹 celery_worker
역할: STT 및 OpenAI 요약 작업 수행

동시성: 4 workers

재시도: 지수 백오프, 최대 3회

🔹 celery_beat
역할: 스케줄링 (자정에 Error 상태 요약 재시도)

🔹 mysql
버전: MySQL 8.0

초기화: mysql/init.sql

타임존: Asia/Seoul

헬스체크: 5초 간격, 최대 10회 재시도

🔹 redis
역할: 세션 관리, Celery 브로커

포트: 6380

데이터 저장: 60초마다 1000개 이상 변경 시 자동 저장

트러블슈팅
📌 문제: Spring Boot가 MySQL에 연결 실패
원인: MySQL 컨테이너가 완전히 준비되기 전에 Spring Boot 시작

해결:

text
depends_on:
  mysql:
    condition: service_healthy
📌 문제: Chrome에서 화면 공유 중단 버튼 클릭 시 로컬 화면 지속
원인: Chrome의 공유 중단 버튼은 ended 이벤트를 발생시키지 않음

해결:

1초마다 화면 공유 상태 확인

3회 연속 종료 확인 시 로컬 화면 정리

📌 문제: OpenAI API 호출 시 타임아웃 발생
원인: 동기 처리로 인한 병목

해결:

FastAPI + Celery 비동기 처리

202 Accepted 즉시 응답 후 백그라운드 작업

지수 백오프 재시도 메커니즘

📌 문제: 오디오 파일을 FastAPI에서 접근 불가
원인: Spring Boot와 FastAPI 컨테이너 간 파일 공유 미설정

해결:

text
volumes:
  - /var/local/vims/audio:/var/local/vims/audio
📌 문제: 컨테이너 재시작 시 데이터 손실
해결:

bash
# 볼륨 확인
docker volume ls

# 볼륨 삭제 없이 재시작
docker-compose restart

# 전체 재빌드 (볼륨 유지)
docker-compose up --build -d
개발 환경
Backend만 로컬 실행
bash
# 외부 서비스만 Docker로 실행
docker-compose up -d mysql redis fastapi celery_worker celery_beat

# Spring Boot 로컬 실행
cd backend
./gradlew bootRun
특정 서비스 재시작
bash
docker-compose restart vims-app
docker-compose restart celery_worker
데이터 초기화
bash
# 컨테이너 및 볼륨 완전 삭제
docker-compose down -v

# 재시작
docker-compose up -d
컨테이너 내부 접속
bash
# Spring Boot
docker-compose exec vims-app bash

# MySQL
docker-compose exec mysql mysql -u vims -pvimspass vims

# Redis
docker-compose exec redis redis-cli -p 6380
팀 정보
프로젝트 기간: 2025년 7월 ~ 2025년 8월

개발 팀: Team VIMS