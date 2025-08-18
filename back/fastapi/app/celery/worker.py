import os
from celery import Celery
from celery.schedules import crontab

# ───────────────────────── Celery 인스턴스
celery_app = Celery(
    "recording_summary",
    broker=os.getenv("CELERY_BROKER_URL", "redis://redis:6380/0"),
    backend=os.getenv("CELERY_RESULT_BACKEND", "redis://redis:6380/1"),
    include=["app.celery.tasks"],  # ← task 모듈 import
)



# ───────────────────────── 기본 설정
celery_app.conf.update(
    task_serializer="json", #작업 메시지를 json으로 직렬화
    result_serializer="json", #작업 결과를 JSON으로 직렬화
    accept_content=["json"], #워커가 JSON만 받아들일 수 있도록 설정
    timezone="Asia/Seoul", #한국 시간 기준 실행``
    enable_utc=False,  # 서울 타임존 기준 실행
)

# ───────────────────────── Beat 스케줄
celery_app.conf.beat_schedule = {
    # 자정 00:00(Seoul)에 ERROR 재큐 태스크 실행
    "retry-error-summaries-midnight": { #BEAT 항목의 식별자
        "task": "retry_error_summaries", # 실행할 celery 태스크의 이름(@shared_task의 name)
        # "schedule": 15 #test용으로 30 초만에 실행
        # "schedule": crontab(minute=0, hour=0, timezone="Asia/Seoul"), #매일 0시 0분에 실행
        "schedule": 60*60*2
        
    },
}
