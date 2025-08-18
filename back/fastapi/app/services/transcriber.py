from app.services.openai_client import get_async_openai
from pathlib import Path

client = get_async_openai()
async def transcribe_text(audio_path: Path,  language: str | None = None) -> str:
    """
    :param audio_path: 로컬 음성 파일 경로 (mp3, wav, m4a, webm, mp4 등 지원)
    :param language: ISO-639-1 코드('ko','en' 등)  ※ 생략하면 자동 감지
    :return: 추출된 텍스트
    """
    # Whisper-1의 권장 입력 크기는 25 MB·24분(±) 내외입니다.
    # 그 이상은 스트리밍 또는 chunking 방식 권장.
    with audio_path.open("rb") as f:
        response = await client.audio.transcriptions.create(
            model="whisper-1",
            file=f,
            language=language,
            # 필요시 prompt·temperature 등 옵션 추가 가능
        )
    return response.text