import asyncio
from celery import shared_task, Task
from sqlalchemy.ext.asyncio import AsyncSession
import logging
from app.db.session import AsyncSessionLocal
from app.db.crud import summary_crud
from app.db.crud import transcript_crud
from app.services.summarizer import summarize_text

logger = logging.getLogger(__name__)

def run_async(coro):
    return asyncio.run(coro) 
# ───────────────────────── ① 실제 요약 작업 태스크
@shared_task(
    bind=True, #첫번째 인자로 self를 주입
    name="summarize_recording",#태스크 이름
    max_retries=3,# 자동 재시도 횟수
    retry_backoff=120,  # 2m → 4m → 8m 마다 재실행
    acks_late=True, #	태스크 성공 후에야 브로커 ack
)
def summarize_task(self: Task, recording_id: str):
    logger.info("[START] summarize_task recording_id=%s try=%s", recording_id, self.request.retries)
    
    async def _work():
        # 1) 텍스트 가져오기
        async with AsyncSessionLocal() as db:
            row = await transcript_crud.get_by_id(db,recording_id)
            if not row or not row.gz_text:
                # 입력이 준비되지 않은 경우 재시도(또는 종료)
                raise RuntimeError("Transcript not ready")
            stt_text: str = row.gz_text
            # 2) 요
        result = await summarize_text(stt_text)
            # 3) 요약 저장
        async with AsyncSessionLocal() as db:
                            # 예: 이미 DONE이면 스킵
            if await summary_crud.is_done(db, recording_id):
                logger.info("[SKIP] id=%s already DONE", recording_id)
                return
            await summary_crud.save_summary(db, recording_id, result)
            await db.commit()
        logger.info("[DONE]  recording_id=%s 저장 완료", recording_id)
    
    try:
        run_async(_work())   
    except Exception as exc:
        logger.exception("[ERROR] recording_id=%s : %s", recording_id, exc)
        raise self.retry(exc=exc)
     
        

# ───────────────────────── ② 2시간 마다 재시작
@shared_task(
    name="retry_error_summaries",
    ignore_result=True,
)
def retry_error_summaries():
    """
    1) status='ERROR' & retry_count<3 & updated_at ≥ 10분 이상 지난 행 조회
    2) summarize_task.delay(...) 로 재큐
    3) retry_count +1
    """
    logger.info("[SCHEDULE] retry_error_summaries 실행 ")
    async def _work():
        async with AsyncSessionLocal() as db:  
            rows = await summary_crud.get_failed_candidates(db)  # SELECT ...
            logger.info("  ├─ 후보 row %d건", len(rows))
            for row in rows:
                summarize_task.delay(row.recording_id)
                logger.info("  │   ↳ recording_id=%s re-queued (retry_count+1)", row.recording_id)
        await db.commit()
    run_async(_work())
