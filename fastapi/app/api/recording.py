from fastapi import APIRouter, Depends, BackgroundTasks, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from app.db.session import AsyncSessionLocal
from app.db.session import get_db
import mimetypes
from app.db.crud import transcript_crud, summary_crud
from app.schemas.stt import TranscriptRequest, TranscriptResponse
from app.schemas.summary import SummaryResponse
from app.services.transcriber import transcribe_text
from app.services.summarizer import summarize_text
from app.utils import gz_str 
import os
from pathlib import Path

MEDIA_ROOT_ENV =  os.getenv("MEDIA_ROOT")
if not MEDIA_ROOT_ENV:
    raise RuntimeError("MEDIA_ROOT env not set")
MEDIA_ROOT =  Path(MEDIA_ROOT_ENV)
MEDIA_ROOT.mkdir(parents=True, exist_ok=True)



router = APIRouter(prefix="/recording/{recording_id}")
@router.post("/jobs", response_model=TranscriptResponse, status_code=202)
async def upload_audio(
    recording_id: str,
    req: TranscriptRequest,
    bg: BackgroundTasks,
    db: AsyncSession = Depends(get_db),
):
    audio_path = MEDIA_ROOT / f"{recording_id}.m4a"
    if not audio_path.exists():
        raise HTTPException(status_code=404, detail=f"audio not found: {audio_path}")
    
    try:
        stat = audio_path.stat()
        size_bytes = stat.st_size
    except Exception as e:
        raise HTTPException(500, f"failed to stat file: {e}")
   
    
    # 1) DB 상태 기록 pending
    await transcript_crud.insert_or_update_pending(db, recording_id)
    await db.commit()
    # 2) 백그라운드 전사 작업 & 요약 저장
    bg.add_task(transcribe_and_summarize, recording_id, str(audio_path))
    return TranscriptResponse(recording_id=recording_id, status="PENDING")





async def transcribe_and_summarize(recording_id: str,local_path:str):
    path = Path(local_path)
    
    #전사 시도
    try:
        stt = await transcribe_text(path,"ko")
    except Exception as e:
        async with AsyncSessionLocal() as db:
          #전사 할때 에러가 발생하면 status ERROR로 세팅
          await transcript_crud.set_error(db,recording_id,str(e))
          await db.commit()
        return
    

    # 2) 전사 저장 (원자 단계)
    async with AsyncSessionLocal() as db:
        await transcript_crud.save_transcript(db, recording_id, stt)
        await db.commit()
       
    # 요약작업
    async with AsyncSessionLocal() as db:
        await summary_crud.insert_or_update_pending(db, recording_id)
        await db.commit()
        
    try:
        summary = await summarize_text(stt)
        print(summary)
        
    except Exception as e:
        async with AsyncSessionLocal() as db:
            await summary_crud.set_error(db, recording_id, str(e))
            await db.commit()
        return
    async with AsyncSessionLocal() as db:
            await summary_crud.save_summary(db, recording_id, summary)
            await db.commit()
   
      
    
@router.get("/summary/{recording_id}", response_model=SummaryResponse)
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
