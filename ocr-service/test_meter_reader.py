import io
from pathlib import Path

import pytest
from fastapi.testclient import TestClient
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from main import app
from meter_reader import _parse

SEGMENTS = {
    "0": "abcdef", "1": "bc", "2": "abged", "3": "abgcd", "4": "fgbc",
    "5": "afgcd", "6": "afgedc", "7": "abc", "8": "abcdefg", "9": "abcdfg",
}
LCD = ((20, 25, 20), (165, 185, 160))
RED_LED = ((255, 60, 40), (18, 8, 8))
GREEN_LED = ((60, 255, 120), (10, 20, 12))

client = TestClient(app)


def display(text, colors=LCD, rotate=0.0, blur=1.0):
    """Draws a seven-segment display as JPEG bytes."""
    ink, background = colors
    w, h, t, m, g = 46, 84, 10, 42, 2
    image = Image.new("RGB", (100 + sum(22 if c == "." else w + 20 for c in text), h + 80), background)
    draw = ImageDraw.Draw(image)
    x, y = 40, 40
    for char in text:
        if char == ".":
            draw.rectangle([x, y + h - t, x + t, y + h], fill=ink)
            x += 22
            continue
        shapes = {
            "a": [(x + t // 2 + g, y), (x + w - t // 2 - g, y), (x + w - t - g, y + t), (x + t + g, y + t)],
            "d": [(x + t // 2 + g, y + h), (x + w - t // 2 - g, y + h), (x + w - t - g, y + h - t), (x + t + g, y + h - t)],
            "g": [(x + t + g, y + m - 5), (x + w - t - g, y + m - 5), (x + w - 5 - g, y + m),
                  (x + w - t - g, y + m + 5), (x + t + g, y + m + 5), (x + 5 + g, y + m)],
            "f": [(x, y + 5 + g), (x + t, y + t + g), (x + t, y + m - 5 - g), (x, y + m - g)],
            "b": [(x + w, y + 5 + g), (x + w - t, y + t + g), (x + w - t, y + m - 5 - g), (x + w, y + m - g)],
            "e": [(x, y + m + g), (x + t, y + m + 5 + g), (x + t, y + h - t - g), (x, y + h - 5 - g)],
            "c": [(x + w, y + m + g), (x + w - t, y + m + 5 + g), (x + w - t, y + h - t - g), (x + w, y + h - 5 - g)],
        }
        for segment in SEGMENTS[char]:
            draw.polygon(shapes[segment], fill=ink)
        x += w + 20
    image = image.rotate(rotate, expand=True, fillcolor=background).filter(ImageFilter.GaussianBlur(blur))
    buffer = io.BytesIO()
    image.save(buffer, "JPEG", quality=85)
    return buffer.getvalue()


def extract(content):
    return client.post("/extract-meter", files={"file": ("meter.jpg", content, "image/jpeg")})


@pytest.mark.parametrize(
    ("text", "colors", "rotate"),
    [
        ("125430.50", LCD, 0),
        ("0087421.75", RED_LED, 2),
        ("45230.10", GREEN_LED, -3),
        ("981234.07", LCD, 4),
        ("11711.17", LCD, 0),
    ],
)
def test_reads_seven_segment_displays(text, colors, rotate):
    body = extract(display(text, colors, rotate)).json()
    assert body["value"] == text
    assert body["confidence"] > 50


def test_blank_photo_has_no_value():
    buffer = io.BytesIO()
    Image.new("RGB", (640, 360), (120, 120, 120)).save(buffer, "JPEG")
    body = extract(buffer.getvalue()).json()
    assert body["value"] is None


def test_rejects_a_file_that_is_not_an_image():
    assert extract(b"not an image").status_code == 422


@pytest.mark.parametrize(
    ("text", "expected"),
    [("12 543.50", "12543.50"), ("12543,50 L", "12543.50"), ("1254B.50", None), ("99.40", "99.40"), ("5", None)],
)
def test_parse_never_guesses(text, expected):
    parsed = _parse(text, 0.9)
    assert (parsed[0] if parsed else None) == expected


def test_a_display_that_detection_cuts_short_is_read_in_full_but_marked_unsure():
    # Text detection finds only "1351" here, which on its own looks like a clean reading.
    body = extract(display("13515.25")).json()
    assert float(body["value"]) == 13515.25
    assert body["confidence"] < 85


def readings(body):
    return [(r["label"], r["value"]) for r in body["readings"]]


def test_a_screen_with_two_nozzles_asks_which_row_is_meant():
    photo = Path(__file__).parent / "testdata" / "two_nozzles.jpg"
    body = extract(photo.read_bytes()).json()
    assert body["value"] is None
    assert readings(body) == [("Nozzle 1", "12543.67"), ("Nozzle 2", "11876.23")]
    assert all(r["confidence"] > 85 for r in body["readings"])


def text_screen(rows, size=44):
    """Draws rows of (label, value) like a dot-matrix pump screen."""
    font = ImageFont.load_default(size)
    image = Image.new("RGB", (760, 60 + len(rows) * (size + 34)), (150, 215, 70))
    draw = ImageDraw.Draw(image)
    for i, (label, value) in enumerate(rows):
        y = 30 + i * (size + 34)
        draw.text((40, y), label, font=font, fill=(25, 45, 20))
        draw.text((380, y), value, font=font, fill=(25, 45, 20))
    buffer = io.BytesIO()
    image.filter(ImageFilter.GaussianBlur(0.8)).save(buffer, "JPEG", quality=88)
    return buffer.getvalue()


def test_a_label_beside_a_single_reading_is_ignored():
    body = extract(text_screen([("Nozzle 2", "11876.23 L")])).json()
    assert body["value"] == "11876.23"
    assert readings(body) == [("Nozzle 2", "11876.23")]


def test_the_totalizer_is_preferred_over_a_sale():
    body = extract(text_screen([("TOTAL", "125430.50 L"), ("SALE", "45.20 L"), ("RATE", "102.50")])).json()
    assert body["value"] == "125430.50"


def test_two_unlabelled_totalizers_are_not_guessed():
    body = extract(text_screen([("", "12543.67"), ("", "11876.23")])).json()
    assert body["value"] is None
    assert readings(body) == [("", "12543.67"), ("", "11876.23")]


def test_one_unreadable_nozzle_row_still_asks():
    body = extract(text_screen([("Nozzle 1", "12543.67 L"), ("Nozzle 2", "ERROR")])).json()
    assert body["value"] is None
    assert readings(body) == [("Nozzle 1", "12543.67")]
