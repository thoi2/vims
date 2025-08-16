from sqlalchemy import Column, String, Text, DateTime, func, Integer, text, ForeignKey
from sqlalchemy.orm import declarative_base

Base = declarative_base()
KST_NOW = func.convert_tz(func.now(), text("'UTC'"), text("'+09:00'"))

class RecordingSummary(Base):
    __tablename__ = "recording_summary"
    recording_id = Column(
        Integer,
        primary_key= True,
        )
    summary = Column(Text, nullable=True)          # 완료 시 저장
    status = Column(String(20), default="PENDING") # PENDING / DONE / ERROR
    created_at = Column(DateTime, server_default=KST_NOW)
    updated_at = Column(DateTime, onupdate=KST_NOW)

class FailedRecording(Base):
    """
    summarize_task 실패 시 원본 텍스트와 메타 정보를 보관
    재시도 성공 또는 영구 실패 판단 후 삭제/아카이브
    """
    __tablename__ = "failed_recording"

    recording_id   = Column(Integer, primary_key=True)
    text         = Column(Text, nullable=False)
    error_msg    = Column(Text, nullable=True)
    retry_count  = Column(Integer, default=0, nullable=False)
    created_at   = Column(DateTime, server_default=KST_NOW)
    updated_at   = Column(DateTime, server_default=KST_NOW,onupdate=KST_NOW)
