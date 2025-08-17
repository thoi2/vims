from pydantic import BaseModel, constr



class SummaryRequest(BaseModel):
    recording_id: int
    stt_text: str

class SummaryResponse(BaseModel):
    recording_id: int
   
    status: str
    summary: str | None = None
