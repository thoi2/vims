from sqlalchemy import Column, String, Text, DateTime, func, Integer, text, TEXT
from sqlalchemy.orm import declarative_base
Base = declarative_base()

class RecordingTranscript(Base):
    __tablename__ = "recording_transcript"

    recording_id   = Column(Integer, primary_key=True)
    # Gzipped 문자열, 최대 수 MB → LONGTEXT
    gz_text      = Column(TEXT, nullable=True)          # 완료 시 저장
    status       = Column(String(20), default="PENDING")    # PENDING / DONE / ERROR
    created_at   = Column(DateTime, server_default=func.now())
    updated_at   = Column(DateTime, onupdate=func.now())