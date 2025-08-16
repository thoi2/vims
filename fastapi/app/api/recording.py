# app/api/recording.py
from fastapi import APIRouter, Depends, BackgroundTasks, HTTPException
from sqlalchemy.ext.asyncio import AsyncSession
from app.db.session import AsyncSessionLocal, get_db
from app.db import crud as _  # (있다면 유지)
from app.db.crud import transcript_crud, summary_crud
from app.schemas.stt import TranscriptRequest, TranscriptResponse
from app.schemas.summary import SummaryResponse
from app.services.transcriber import transcribe_text
from app.services.summarizer import summarize_text
from pathlib import Path
import os
import logging

logger = logging.getLogger(__name__)

MEDIA_ROOT_ENV = os.getenv("MEDIA_ROOT")
if not MEDIA_ROOT_ENV:
    raise RuntimeError("MEDIA_ROOT env not set")
MEDIA_ROOT = Path(MEDIA_ROOT_ENV)
MEDIA_ROOT.mkdir(parents=True, exist_ok=True)

# 🔁 경로 통일: /recording
router = APIRouter(prefix="/recording", tags=["recording"])

@router.post("/jobs/{recording_id}", response_model=TranscriptResponse, status_code=202)
async def upload_audio(
    recording_id: str,
    req: TranscriptRequest,                # req 안에 file_name 이 와야 함
    bg: BackgroundTasks,
    db: AsyncSession = Depends(get_db),
):
    # ✅ 스프링이 보내는 파일명으로 m4a 경로 계산
    if not getattr(req, "file_name", None):
        raise HTTPException(status_code=400, detail="file_name is required")
    base = Path(req.file_name).stem
    audio_path = MEDIA_ROOT / f"{base}.m4a"

    if not audio_path.exists():
        raise HTTPException(status_code=404, detail=f"audio not found: {audio_path}")

    try:
        size_bytes = audio_path.stat().st_size
        logger.info("[REC] id=%s file=%s size=%d", recording_id, audio_path, size_bytes)
    except Exception as e:
        raise HTTPException(500, f"failed to stat file: {e}")

    # 1) DB 상태 기록: PENDING
    await transcript_crud.insert_or_update_pending(db, recording_id)
    await db.commit()

    # 2) 백그라운드 작업 큐
    bg.add_task(transcribe_and_summarize, recording_id, str(audio_path))
    return TranscriptResponse(recording_id=recording_id, status="PENDING")


async def transcribe_and_summarize(recording_id: str, local_path: str):
    path = Path(local_path)

    # 전사
    try:
        stt = await transcribe_text(path, "ko")
    except Exception as e:
        async with AsyncSessionLocal() as db:
            await transcript_crud.set_error(db, recording_id, str(e))
            await db.commit()
        return

    # 전사 저장
    async with AsyncSessionLocal() as db:
        await transcript_crud.save_transcript(db, recording_id, stt)
        await db.commit()

    # 요약: pending -> 결과 저장
    async with AsyncSessionLocal() as db:
        await summary_crud.insert_or_update_pending(db, recording_id)
        await db.commit()

    try:
        summary = await summarize_text(stt)
    except Exception as e:
        async with AsyncSessionLocal() as db:
            await summary_crud.set_error(db, recording_id, str(e))
            await db.commit()
        return

    async with AsyncSessionLocal() as db:
        await summary_crud.save_summary(db, recording_id, summary)
        await db.commit()


# 🔁 중복 파라미터 제거: prefix에 {recording_id} 없음 → 라우트에서 한 번만 사용
@router.get("/{recording_id}/summary", response_model=SummaryResponse)
async def get_summary(
    recording_id: str,
    db: AsyncSession = Depends(get_db),
):
    row = await summary_crud.get_by_id(db, recording_id)
    if not row:
        raise HTTPException(status_code=404, detail="recording not found")
    return SummaryResponse(
        recording_id=row.recording,
        status=row.status,
        summary=row.summary,
    )
