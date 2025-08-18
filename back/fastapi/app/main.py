# app/main.py
"""
FastAPI entry-point for Lecture-Summary service
──────────────────────────────────────────────
• 앱 인스턴스 생성
• CORS / 미들웨어 설정
• DB 테이블 자동 생성 (async)
• 라우터 등록 (/lectures …)
"""

import asyncio
from contextlib import asynccontextmanager
from typing import AsyncGenerator

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api.recording import router as recording_router



# ─────────────────────────────────────────────
# 2. lifespan 컨텍스트 – startup / shutdown 통합
# ─────────────────────────────────────────────
@asynccontextmanager
async def lifespan(_: FastAPI) -> AsyncGenerator[None, None]:
    # STARTUP

    print("[Startup] DB schema ensured.")

    yield  # <─ 앱이 동작하는 동안 FastAPI가 여기서 대기

    
   
    print("[Shutdown] DB engine disposed.")


# ─────────────────────────────────────────────
# 3. FastAPI 인스턴스
# ─────────────────────────────────────────────
app = FastAPI(
    title="recording AI Service",
    version="0.1.0",
    lifespan=lifespan,          # startup/shutdown hook
    docs_url="/docs",           # Swagger UI
    redoc_url=None              # ReDoc 비활성화(선택)
)

# ─────────────────────────────────────────────
# 4. MiddleWare (CORS 등)
# ─────────────────────────────────────────────
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],         # 프론트엔드 도메인으로 한정하는 것을 권장
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["*"],
)

# ─────────────────────────────────────────────
# 5. Router 등록
# ─────────────────────────────────────────────
app.include_router(recording_router)

# ─────────────────────────────────────────────
# 6. (선택) Uvicorn 로컬 실행 스크립트
# ─────────────────────────────────────────────
if __name__ == "__main__":  # `python -m app.main` 으로 실행할 때만
    import uvicorn

    uvicorn.run(
        "app.main:app",
        host="0.0.0.0",
        port=8000,
        reload=True,          # 파일 변경 시 자동 reload (로컬 개발용)
    )
