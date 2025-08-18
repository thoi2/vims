from sqlalchemy import insert
from sqlalchemy.dialects.mysql import insert as mysql_insert
from app.db.models.recording_summary import RecordingSummary, FailedRecording
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, update, delete
from typing import Optional
from datetime import datetime, timedelta, timezone
#open api 호출시 시간이 걸리니까 일단은 pending 상태로 summary 없이 삽입
async def insert_or_update_pending(db, recording_id):
     # [1] 1차 캐시 먼저 확인 → 동일 세션 내 중복 add 방지
    obj: RecordingSummary | None = await db.get(RecordingSummary, recording_id)
    if obj:                         # 이미 있으면
        obj.status = "PENDING"      #  클래스 속성만 바꾸면 ⇒ flush 시 UPDATE 자동 발생
    else:
        obj = RecordingSummary(
            recording_id=recording_id,
            status="PENDING",
        )

    db.add(obj)

    return obj
async def is_done(db: AsyncSession, recording_id: str) -> bool:
    """
    해당 recording_id의 요약이 이미 완료 상태인지 확인.
    존재 확인만 하므로 가장 가벼운 SELECT 1 ... LIMIT 1 형태 사용.
    커밋 불필요.
    """
    stmt = (
        select(RecordingSummary.recording_id)
        .where(
            RecordingSummary.recording_id == recording_id,
            RecordingSummary.status == "DONE"        # Enum이면 SummaryStatus.DONE
        )
        .limit(1)
    )
    result = await db.execute(stmt)
    return result.scalar_one_or_none() is not None
#openAI 요약이 완전히 끄나면 DONE 상태로 변경후 저장
async def save_summary(
        db: AsyncSession, recording_id : int, summary: str):
    obj: RecordingSummary | None = await db.get(RecordingSummary, recording_id)
    if obj is None:
        raise ValueError(f"recording_id={recording_id} not found")
    obj.summary = summary
    obj.status = "DONE"
    db.add(obj)
    return obj

# 요약 실패시
async def set_error(
        db: AsyncSession, recording_id : int, msg :str
        ):
    """
    에러 상태로 보관 (나중에 다시 요청 하든 뭘하든 할게)
    """
    obj: RecordingSummary | None = await db.get(RecordingSummary, recording_id)
    if obj is None:
        raise ValueError(f"recording_id={recording_id} not found")

    obj.status = "ERROR"
    obj.summary = f"[ERROR] {msg[:500]}"   # ▶ 500자 안으로 절단(로그 테이블 따로 두는 걸 권장)
    db.add(obj)
    

async def get_by_id(
    db: AsyncSession, recording_id: str
) -> Optional[RecordingSummary]:
    """
    • 단순 조회만 하므로 SELECT + scalars().first() 사용.
    • 캐시된 상태가 필요 없다면 expire_on_commit=False 세션 옵션으로
      1번 select 로 종료.
    """
    stmt = select(RecordingSummary).where(RecordingSummary.recording_id == recording_id)
    result = await db.execute(stmt)
    return result.scalars().first()

KST = timezone(timedelta(hours=9))


# ② 재시도 후보 조회
async def get_failed_candidates(db: AsyncSession, max_retries: int = 3):
    stmt = select(RecordingSummary).where(RecordingSummary.status == "ERROR")
    res = await db.execute(stmt)
    return res.scalars().all()
