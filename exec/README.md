# VIMS - Video Conference & LMS Platform

> **V**ideo **C**onference **S**ystem with **I**ntegrated **M**anagement & **S**ummary  
> WebRTC 기반 화상 강의와 LMS를 통합한 온라인 교육 플랫폼

<br>

## 목차

- [프로젝트 소개](#프로젝트-소개)
- [주요 기능](#주요-기능)
- [기술 스택](#기술-스택)
- [시스템 아키텍처](#시스템-아키텍처)
- [시작하기](#시작하기)
- [서비스 구성](#서비스-구성)
- [개발 가이드](#개발-가이드)
- [트러블슈팅](#트러블슈팅)
- [팀 정보](#팀-정보)

<br>

---

<br>

## 프로젝트 소개

### 왜 VIMS인가?

기존 온라인 교육 플랫폼의 한계를 극복하기 위해 탄생했습니다.

| Pain Point | VIMS 솔루션 |
|-----------|------------|
| 강의 일정 관리 복잡함 | 통합 LMS 캘린더 시스템 |
| 실시간 소통 부족 | WebSocket 기반 실시간 채팅 |
| 반복 학습 불가 | 자동 녹화 + 라이브러리 |
| 강의 내용 정리 어려움 | AI 자동 요약 생성 |
| 외부 도구 연동 필요 | All-in-One 플랫폼 |

<br>

### 핵심 가치

화상 강의 플랫폼 + LMS = VIMS
(실시간) (관리) (통합 교육 솔루션)



강사와 수강생 모두를 위한 **완전한 온라인 교육 환경**을 제공합니다.

<br>

---

<br>

## 주요 기능

### 실시간 화상 강의

- **WebRTC 기반 30인 동시 접속**
- **4가지 레이아웃**: 기본, 역순, 집중, 가로
- **화면 공유**: Chrome 브라우저 이슈 해결
- **자동 녹화 및 저장**

**기술적 하이라이트**: Chrome의 화면 공유 중단 버튼 이벤트 미발생 문제를 1초 간격 폴링 + 3회 연속 체크로 해결

<br>

### 강의 관리 시스템 (LMS)

- **Course 관리**: 커리큘럼 구성 및 강의 생성
- **일정 관리**: 스케줄링 및 자동 알림
- **수강생 관리**: 출석 체크 및 진도율 모니터링
- **라이브러리**: 녹화 강의 아카이브 및 댓글 기능

<br>

### 실시간 채팅 및 강의 제어

**WebSocket 기반 양방향 소통**

#### 강사 권한 기능

- 강제 퇴장
- 수강생 카메라 제어
- 수강생 음소거

<br>

### AI 기반 강의 요약

#### 처리 흐름

강의 녹화 → 음성 추출 → FastAPI 요청 → Pending 저장
↓
Celery Worker → STT + GPT 요약
↓
성공: Done 상태 / 실패: 재시도 (최대 3회) → Error 상태


#### 주요 특징

- **비동기 처리**: Celery + Redis 백그라운드 작업
- **자동 재시도**: 지수 백오프 방식, 최대 3회
- **배치 작업**: 자정에 실패 건 재처리

<br>

---

<br>

## 기술 스택

### Backend

Spring Boot 3.x (Java 21)
├── Spring WebFlux (비동기)
├── Spring Security + JWT (인증)
├── WebSocket (실시간 통신)
└── R2DBC (비차단 DB)



### AI/ML

FastAPI (Python)
├── Celery (작업 큐)
├── OpenAI API (GPT)
└── Whisper STT



### Infrastructure

| 카테고리 | 기술 |
|---------|------|
| **WebRTC** | LiveKit, STUN/TURN |
| **Database** | MySQL 8.0, Redis |
| **Storage** | AWS S3, MinIO, CloudFront |
| **DevOps** | Docker, Docker Compose, Nginx |

<br>

---

<br>

## 시스템 아키텍처


                ┌─────────────┐
                │   사용자     │
                └──────┬──────┘
                       │
                ┌──────▼──────────────┐
                │   Nginx (80)       │
                └──────┬──────────────┘
                       │
          ┌────────────┼────────────┐
          │                         │
   ┌──────▼──────┐         ┌───────▼────────┐
   │ Spring Boot │         │    FastAPI     │
   │   (8081)    │         │    (8000)      │
   │             │         │                │
   │ - REST API  │◄────────┤ - AI 요약      │
   │ - WebSocket │         │ - Celery 관리  │
   │ - JWT Auth  │         │                │
   └──────┬──────┘         └────────────────┘
          │
          │
┌─────────┼─────────┐
│         │         │
▼         ▼         ▼
┌────────┐ ┌──────┐ ┌────────┐ ┌──────────────┐
│ MySQL │ │ Redis│ │ MinIO │ │ Celery Worker│
│ (3306) │ │(6380)│ │ (9000) │ │ - STT 처리 │
└────────┘ └──────┘ └────────┘ │ - GPT 요약 │
└──────────────┘
│
▼
┌──────────────────┐
│ AWS S3 + CDN │
└──────────────────┘


<br>

---

<br>

## 시작하기

### 사전 요구사항

| 항목 | 버전 | 비고 |
|-----|------|------|
| Docker | 20.10+ | 필수 |
| Docker Compose | 2.0+ | 필수 |
| RAM | 8GB+ | 권장 (미디어 서버) |

<br>

### 빠른 시작

#### 1단계. 저장소 클론

git clone https://your-repo-url/BE-VIMS.git
cd BE-VIMS


#### 2단계. 환경 변수 설정

cp .env.example .env.dev
nano .env.dev


<details>
<summary><b>환경 변수 예시 보기</b></summary>

Database
SPRING_DATASOURCE_USERNAME=vims
SPRING_DATASOURCE_PASSWORD=your_data_pass

Redis
SPRING_DATA_REDIS_HOST=redis
SPRING_DATA_REDIS_PORT=6380

Google OAuth2
GOOGLE_CLIENT_ID=your_client_id
GOOGLE_CLIENT_SECRET=your_client_secret
GOOGLE_REDIRECT_URI=http://localhost:8081/login/oauth2/code/google

LiveKit
LIVEKIT_API_KEY=your_livekit_key
LIVEKIT_API_SECRET=your_livekit_secret
LIVEKIT_BASE_URL=ws://livekit-server:7880

JWT
JWT_SECRET=your_jwt_secret_key

AWS S3
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_BUCKET_NAME=your_bucket
AWS_REGION=us-east-1

CloudFront
CDN_DOMAIN=www.vims502.shop
CDN_KEY_PAIR_ID=your_keypair_id

MinIO
MINIO_ENDPOINT=http://host.docker.internal:9000
MINIO_ACCESS_KEY=minioadmin
MINIO_SECRET_KEY=minioadmin

FastAPI
FAST_API_URL=http://fastapi:8000

Storage
AUDIO_LOCAL_DIR=/var/local/vims/audio



</details>

<br>

#### 3단계. CloudFront 인증서 배치

mkdir -p secrets
cp /path/to/your/cf-private-pkcs8.pem secrets/
chmod 600 secrets/cf-private-pkcs8.pem



#### 4단계. 공유 디렉터리 생성

sudo mkdir -p /var/local/vims/audio
sudo chown 100:101 /var/local/vims/audio


#### 5단계. 서비스 실행

전체 빌드 및 시작
docker-compose up --build -d

로그 확인
docker-compose logs -f


#### 6단계. 상태 확인

컨테이너 상태
docker-compose ps

MySQL 헬스체크
docker-compose exec mysql mysqladmin ping -h localhost -u root -prootpass


<br>

### 포트 매핑

| 서비스 | 포트 | 설명 |
|--------|------|------|
| **Nginx** | `80` | 웹 서버 |
| **Spring Boot** | `8081` | 백엔드 API |
| **FastAPI** | `8000` | AI 요약 API |
| **MySQL** | `3306` | 데이터베이스 |
| **Redis** | `6380` | 캐시 & 메시지 브로커 |
| **MinIO** | `9000` | 로컬 스토리지 |

<br>

---

<br>

## 서비스 구성

### vims-app (Spring Boot)

역할: REST API, WebSocket, 인증/인가
포트: 8081
의존성: MySQL, Redis
볼륨: /var/local/vims/audio



### fastapi

역할: AI 요약 API, Celery Task 등록
포트: 8000
의존성: MySQL, Redis
볼륨: /var/local/vims/audio (vims-app과 공유)



### celery_worker

역할: STT 및 OpenAI 요약 작업
동시성: 4 workers
재시도: 지수 백오프, 최대 3회


### celery_beat

역할: 스케줄러
작업: 자정에 Error 상태 요약 재시도



### mysql

버전: MySQL 8.0
초기화: mysql/init.sql
타임존: Asia/Seoul
헬스체크: 5초 간격, 10회 재시도


### redis

역할: 세션 관리, Celery 브로커
포트: 6380
영속성: 60초마다 1000개 이상 변경 시 자동 저장



<br>

---

<br>

## 개발 가이드

### 로컬 개발 환경

#### Backend만 로컬에서 실행

1. 외부 서비스만 Docker로 실행
docker-compose up -d mysql redis fastapi celery_worker celery_beat

2. Spring Boot 로컬 실행
cd backend
./gradlew bootRun


<br>

### 서비스 제어

#### 특정 서비스 재시작

docker-compose restart vims-app
docker-compose restart celery_worker



#### 특정 서비스 로그 확인

docker-compose logs -f fastapi
docker-compose logs -f mysql



#### 전체 서비스 중지

docker-compose down



<br>

### 데이터 관리

#### 볼륨 확인

docker volume ls



#### 볼륨 유지하고 재시작

docker-compose restart



#### 데이터 완전 삭제 후 재시작

docker-compose down -v
docker-compose up -d



<br>

### 컨테이너 접속

#### Spring Boot 컨테이너

docker-compose exec vims-app bash



#### MySQL CLI

docker-compose exec mysql mysql -u vims -pvimspass vims


#### Redis CLI

docker-compose exec redis redis-cli -p 6380



<br>

---

<br>

## 트러블슈팅

### Spring Boot가 MySQL에 연결 실패

**증상**  
애플리케이션 시작 시 DB 연결 오류

**원인**  
MySQL 컨테이너가 완전히 준비되기 전에 Spring Boot 시작

**해결**  
`docker-compose.yml`에 헬스체크 의존성 추가

depends_on:
mysql:
condition: service_healthy



<br>

### Chrome 화면 공유 중단 버튼 이슈

**증상**  
Chrome의 "공유 중단" 버튼 클릭 시 로컬 화면이 계속 표시됨

**원인**  
Chrome의 공유 중단 버튼은 `ended` 이벤트를 발생시키지 않음

**해결**

- 1초 간격으로 화면 공유 상태 폴링
- 3회 연속 종료 확인 시 로컬 화면 정리

<br>

### OpenAI API 타임아웃

**증상**  
강의 요약 생성 중 타임아웃 발생

**원인**  
동기 처리로 인한 병목 현상

**해결**

1. FastAPI + Celery 비동기 처리 구조 도입
2. `202 Accepted` 즉시 응답
3. 백그라운드에서 작업 수행
4. 지수 백오프 재시도 메커니즘 적용

<br>

### FastAPI가 오디오 파일 접근 불가

**증상**  
Celery Worker에서 오디오 파일을 찾을 수 없음

**원인**  
컨테이너 간 파일 공유 미설정

**해결**  
`docker-compose.yml`에 동일 볼륨 마운트

volumes:

/var/local/vims/audio:/var/local/vims/audio


<br>

### 컨테이너 재시작 시 데이터 손실

**증상**  
재시작 후 이전 데이터가 사라짐

**원인**  
볼륨을 삭제하는 명령어 사용

**해결**

잘못된 방법 (데이터 삭제됨)
docker-compose down -v

올바른 방법 (데이터 유지)
docker-compose restart
docker-compose up --build -d


<br>

---

<br>

## 팀 정보

| 항목 | 내용 |
|-----|------|
| **프로젝트 기간** | 2025년 7월 ~ 2025년 8월 |
| **개발 팀** | Team VIMS |
| **목적** | 교육 프로젝트 |

<br>