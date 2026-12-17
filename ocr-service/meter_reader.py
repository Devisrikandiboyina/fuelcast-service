"""Reads a fuel dispenser totalizer from a photo."""

import re
from dataclasses import dataclass

import cv2
import numpy as np
from rapidocr import RapidOCR

MAX_SIDE = 1600
MIN_DIGITS = 4
MAX_DIGITS = 12
UNSURE = 0.5
NUMBER = re.compile(r"\d+(?:\.\d{1,3})?")


@dataclass
class MeterResult:
    value: str | None
    confidence: int
    raw_text: str


@dataclass
class _Box:
    text: str
    score: float
    left: float
    top: float
    right: float
    bottom: float

    @property
    def height(self) -> float:
        return self.bottom - self.top

    @property
    def middle(self) -> float:
        return (self.top + self.bottom) / 2


class MeterReader:
    def __init__(self) -> None:
        self._engine = RapidOCR()

    def read(self, content: bytes) -> MeterResult:
        image = cv2.imdecode(np.frombuffer(content, np.uint8), cv2.IMREAD_COLOR)
        if image is None:
            raise ValueError("The file is not a readable image")
        image = _shrink(image)

        boxes = self._detect(image)
        raw_text = " ".join(b.text for b in boxes)
        candidates = [c for c in (self._read_line(image, line) for line in _lines(boxes)) if c]
        if not candidates:
            return MeterResult(None, 0, raw_text)

        # The totalizer has more digits than the sale volume, amount or rate shown beside it.
        value, score = max(candidates, key=lambda c: (len(c[0].replace(".", "")), c[1]))
        return MeterResult(value, round(score * 100), raw_text)

    def _detect(self, image: np.ndarray) -> list[_Box]:
        # The 180-degree classifier mistakes seven-segment digits for upside-down text.
        # Every flag is passed on every call because the engine remembers the previous ones.
        result = self._engine(image, use_det=True, use_cls=False, use_rec=True)
        if getattr(result, "boxes", None) is None:
            return []
        return [
            _Box(text, float(score), *box.min(axis=0), *box.max(axis=0))
            for box, text, score in zip(result.boxes, result.txts, result.scores)
        ]

    def _read_line(self, image: np.ndarray, line: list[_Box]) -> tuple[str, float] | None:
        digits = [b for b in line if any(ch.isdigit() for ch in b.text)]
        if not digits:
            return None

        # Detection can split one display or clip a thin leading 1, so read a wider strip in one pass.
        height = max(b.height for b in digits)
        top = max(0, int(min(b.top for b in digits) - height * 0.15))
        left = max(0, int(min(b.left for b in digits) - height * 0.6))
        bottom = int(max(b.bottom for b in digits) + height * 0.15)
        right = min(image.shape[1], int(max(b.right for b in digits) + height * 0.6))
        reading = self._recognise(image[top:bottom, left:right])
        if reading is None and len(digits) == 1:
            reading = _parse(digits[0].text, digits[0].score)

        # Detection can also miss the end of a display. Cutting digits off still reads as a clean number,
        # so when there is more ink beside the strip, read that too before trusting the result.
        wide_left, wide_right = _ink_extent(image[top:bottom], left, right, int(height))
        if (wide_left, wide_right) == (left, right):
            return reading
        wider = self._recognise(image[top:bottom, wide_left:wide_right])
        if reading is None:
            return wider
        if wider and wider[0] == reading[0]:
            return reading
        # The two disagree: offer the fuller one, marked as unsure so the photo is checked or taken again.
        best = wider if wider and _digits(wider) > _digits(reading) else reading
        return best[0], min(best[1], UNSURE)

    def _recognise(self, strip: np.ndarray) -> tuple[str, float] | None:
        result = self._engine(strip, use_det=False, use_cls=False, use_rec=True)
        return _parse(result.txts[0], float(result.scores[0])) if result.txts else None


def _shrink(image: np.ndarray) -> np.ndarray:
    scale = MAX_SIDE / max(image.shape[:2])
    return cv2.resize(image, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA) if scale < 1 else image


def _lines(boxes: list[_Box]) -> list[list[_Box]]:
    """Groups boxes that sit side by side on the same display row."""
    lines: list[list[_Box]] = []
    for box in sorted(boxes, key=lambda b: b.left):
        for line in lines:
            last = line[-1]
            height = max(last.height, box.height)
            if abs(last.middle - box.middle) < height * 0.4 and box.left - last.right < height * 1.2:
                line.append(box)
                break
        else:
            lines.append([box])
    return lines


def _digits(reading: tuple[str, float]) -> int:
    return len(reading[0].replace(".", ""))


def _ink_extent(row: np.ndarray, left: int, right: int, reach: int) -> tuple[int, int]:
    """Widens a strip while there are more marks within one digit height of its ends."""
    gray = cv2.cvtColor(row, cv2.COLOR_BGR2GRAY)
    threshold, _ = cv2.threshold(gray[:, left:right], 0, 255, cv2.THRESH_BINARY + cv2.THRESH_OTSU)
    bright = gray > threshold
    ink = bright if bright[:, left:right].mean() < 0.5 else ~bright
    marked = np.flatnonzero(ink.mean(axis=0) > 0.08)
    start, end, margin = left, right, reach // 2
    for column in marked[marked >= right]:
        if column - end > reach:
            break
        end = int(column) + 1
    for column in marked[marked < left][::-1]:
        if start - column > reach:
            break
        start = int(column)
    if end > right:
        end = min(row.shape[1], end + margin)
    if start < left:
        start = max(0, start - margin)
    return start, end


def _parse(text: str, score: float) -> tuple[str, float] | None:
    """Accepts text that is a meter number, and never guesses a digit from a letter."""
    compact = re.sub(r"\s+", "", text).replace(",", ".")
    compact = re.sub(r"(?i)(ltrs?|lt|l)\.?$", "", compact)
    if not NUMBER.fullmatch(compact):
        return None
    if not MIN_DIGITS <= len(compact.replace(".", "")) <= MAX_DIGITS:
        return None
    return compact, score
