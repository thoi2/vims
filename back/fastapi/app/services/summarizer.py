
from app.services.openai_client import get_async_openai
#env 불러오기
client = get_async_openai()

async def summarize_text(text: str) -> str:
    prompt = (
        "당신은 대학 강의를 5~7문장으로 요약하는 비서입니다.\n\n"
        f"{text}\n\n---\n강의 핵심을 한국어 평문으로 요약:"
    )
    rsp = await client.chat.completions.create(
        model="gpt-4o-mini",
        messages=[{"role": "user", "content": prompt}],
        max_tokens=512,
        temperature=0.2,
    )
    return rsp.choices[0].message.content.strip()
