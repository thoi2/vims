import os, httpx
from functools import lru_cache
from openai import AsyncOpenAI
# ① 한 프로세스 내에서 단 하나만 만들도록 캐싱(싱글턴)
# 그렇지 않으면 매 요청마다 TCP handshake 진행
@lru_cache(maxsize=1)
def get_async_openai() -> AsyncOpenAI:
    client = AsyncOpenAI(
        # GMS 전용 엔드포인트
        base_url= os.getenv("GMS_URL"),
        api_key =os.getenv("OPENAI_API_KEY")
    )
    return client
