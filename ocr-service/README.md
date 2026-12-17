# FuelCast OCR service

Reads the totalizer digits from a meter photo. Only the Spring Boot backend calls it.

## Run (Windows)

```bat
cd ocr-service
py -m venv .venv
.venv\Scripts\pip install -r requirements.txt
.venv\Scripts\uvicorn main:app --host 127.0.0.1 --port 8090
```

Check it: http://127.0.0.1:8090/health

The OCR models ship inside the `rapidocr` package, so nothing else is downloaded or installed.

## Settings

| Where | Setting | Default |
|---|---|---|
| This service | `OCR_API_KEY` | empty (no key) |
| Backend | `OCR_BASE_URL` | `http://127.0.0.1:8090` |
| Backend | `OCR_API_KEY` | empty; must match this service |

Keep the service on `127.0.0.1`. If it must run on another machine, set the same `OCR_API_KEY` on both sides.

## Tests

```bat
.venv\Scripts\pip install pytest httpx pillow
.venv\Scripts\pytest
```

The tests use drawn displays. Try it with real photos from your own dispensers before relying on it.
