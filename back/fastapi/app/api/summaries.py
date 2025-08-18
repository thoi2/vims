from fastapi import APIRouter, Depends, BackgroundTasks, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from app.db.session import get_db
from app.db.crud import summary_crud
from app.schemas.summary import SummaryRequest, SummaryResponse
from app.services.summarizer import summarize_text

router = APIRouter(prefix="/recording/summaries")

# 이부분 수정필요: spring에서 stt를 전달하는 것이 아닌 음성을 전달하기 때문에
# 음성이 전달 되면 whisper로 stt 요청하고 text를 저장과 동시에 요약 요청
@router.post("/{recording_id}", response_model=SummaryResponse, status_code=202)
async def create_summary(
    recording_id: str,
    req: SummaryRequest,
    bg: BackgroundTasks,
    db: AsyncSession = Depends(get_db),
):
    # 1) DB 상태 기록 pending
    await summary_crud.insert_or_update_pending(db, recording_id)
    # 2) 백그라운드 요약 작업
    bg.add_task(run_summary_job, recording_id, req.stt_text, db)
    return SummaryResponse(recording_id=recording_id, status="PENDING")

async def run_summary_job(recording_id: str, text: str, db: AsyncSession):
    try:
        result = await summarize_text(text)
        # ── 2) 성공 경로 : 요약 저장 + 실패 테이블 정리 (같은 트랜잭션)
        async with db.begin():                       # <─ 트랜잭션 시작
            await summary_crud.save_summary(db, recording_id, result)
            
    except Exception as e:
        # ── 3) 실패 경로 : 상태 ERROR & 실패 테이블 upsert (같은 트랜잭션)
        async with db.begin():
            await summary_crud.set_error(db, recording_id, str(e))
            await summary_crud.upsert_failed_recording(db,recording_id,text,str(e))

@router.get("/{recording_id}", response_model=SummaryResponse)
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
