from sqlalchemy import insert
from sqlalchemy.dialects.mysql import insert as mysql_insert
from app.db.models.recording_transcript import RecordingTranscript
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, update, delete
from typing import Optional
from datetime import datetime, timedelta, timezone
#open api 호출시 시간이 걸리니까 일단은 pending 상태로 summary 없이 삽입
async def insert_or_update_pending(db, recording_id):
     # [1] 1차 캐시 먼저 확인 → 동일 세션 내 중복 add 방지
    obj: RecordingTranscript | None = await db.get(RecordingTranscript, recording_id)
    if obj:                         # 이미 있으면
        obj.status = "PENDING"      #  클래스 속성만 바꾸면 ⇒ flush 시 UPDATE 자동 발생
    else:
        obj = RecordingTranscript(
            recording_id=recording_id,
            status="PENDING",
        )
        db.add(obj)

    return obj

#전사 작업이 끝나면 done으로 변경후 저장
async def save_transcript(
        db: AsyncSession, recording_id : int, gz_text: str ):
    obj: RecordingTranscript | None = await db.get(RecordingTranscript, recording_id)
    if obj is None:
        raise ValueError(f"recording_id={recording_id} not found")
    obj.gz_text = gz_text
    obj.status = "DONE"

    db.add(obj)

    return obj



async def get_by_id(
    db: AsyncSession, recording_id: str
) -> Optional[RecordingTranscript]:
    """
    • 단순 조회만 하므로 SELECT + scalars().first() 사용.
    • 캐시된 상태가 필요 없다면 expire_on_commit=False 세션 옵션으로
      1번 select 로 종료.
    """
    stmt = select(RecordingTranscript).where(RecordingTranscript.recording_id == recording_id)
    result = await db.execute(stmt)
    return result.scalars().first()

KST = timezone(timedelta(hours=9))


# 요약 실패시
async def set_error(
        db: AsyncSession, recording_id : int, msg :str
        ):
    """
    에러 상태로 보관 (나중에 다시 요청 하든 뭘하든 할게)
    """
    obj: RecordingTranscript | None = await db.get(RecordingTranscript, recording_id)
    if obj is None:
        raise ValueError(f"recording_id={recording_id} not found")

    obj.status = "ERROR"
    obj.gz_text = f"[ERROR] {msg[:500]}"   # ▶ 500자 안으로 절단(로그 테이블 따로 두는 걸 권장)
    
    db.add(obj)

    return obj
# ② 재시도 후보 조회
async def get_failed_candidates(db: AsyncSession):
    stmt = select(RecordingTranscript).where(RecordingTranscript.status == "ERROR")
    res = await db.execute(stmt)
    return res.scalars().all()
