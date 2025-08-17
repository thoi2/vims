from pydantic import BaseModel, constr



class TranscriptRequest(BaseModel):
    recording_id: int
    file_name: str

class TranscriptResponse(BaseModel):
    recording_id: int
    status: str
    gz_text: str | None = None
