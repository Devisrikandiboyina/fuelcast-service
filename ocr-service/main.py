"""FuelCast OCR service. Called only by the Spring Boot backend, never by the browser."""

import os
import secrets
from dataclasses import asdict
from threading import Lock
from typing import Annotated

from fastapi import FastAPI, File, Header, HTTPException, UploadFile

from meter_reader import MeterReader

API_KEY = os.getenv("OCR_API_KEY", "")
MAX_BYTES = 10 * 1024 * 1024

app = FastAPI(title="FuelCast OCR Service")
reader = MeterReader()
lock = Lock()


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP"}


@app.post("/extract-meter")
def extract_meter(
    file: Annotated[UploadFile, File()],
    x_api_key: Annotated[str, Header()] = "",
) -> dict[str, object]:
    if API_KEY and not secrets.compare_digest(x_api_key.encode(), API_KEY.encode()):
        raise HTTPException(401, "Invalid API key")
    content = file.file.read(MAX_BYTES + 1)
    if len(content) > MAX_BYTES:
        raise HTTPException(413, "Image is larger than 10 MB")
    try:
        with lock:  # the engine is not documented as thread-safe
            result = reader.read(content)
    except ValueError as error:
        raise HTTPException(422, str(error)) from error
    return {
        "value": result.value,
        "confidence": result.confidence,
        "rawText": result.raw_text,
        "readings": [asdict(r) for r in result.readings],
    }
