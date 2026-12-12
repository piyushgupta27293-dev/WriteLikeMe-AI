from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

PAGE_WIDTH = 1240
PAGE_HEIGHT = 1754
INK = (31, 74, 151)


def _font(size):
    for candidate in (
        "segoepr.ttf",
        "comic.ttf",
        "C:/Windows/Fonts/segoepr.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Oblique.ttf",
    ):
        try:
            return ImageFont.truetype(candidate, size)
        except OSError:
            continue
    return ImageFont.load_default()


def _wrap(draw, text, font, max_width):
    lines = []
    for paragraph in text.splitlines() or [""]:
        words = paragraph.split()
        line = ""
        for word in words:
            candidate = word if not line else line + " " + word
            if line and draw.textlength(candidate, font=font) > max_width:
                lines.append(line)
                line = word
            else:
                line = candidate
        lines.append(line)
    return lines


def render_pages(text, output_dir, file_id, style="ruled", writing_area=None):
    if style not in {"ruled", "plain", "margins", "college"}:
        raise ValueError("Unsupported page style.")
    font = _font(42)
    line_height = 64
    margin_x = 122 if style in {"margins", "college"} else 92
    area = writing_area if style == "college" else None
    x = round(PAGE_WIDTH * area["left"] / 100) if area else margin_x + 38
    start_y = round(PAGE_HEIGHT * area["top"] / 100) if area else (238 if style == "college" else 140)
    end_x = round(PAGE_WIDTH * area["right"] / 100) if area else PAGE_WIDTH - 80
    end_y = round(PAGE_HEIGHT * area["bottom"] / 100) if area else PAGE_HEIGHT - 100
    scratch = ImageDraw.Draw(Image.new("RGB", (1, 1)))
    lines = _wrap(scratch, text, font, max(100, end_x - x))
    capacity = max(1, (end_y - start_y) // line_height)
    chunks = [lines[index:index + capacity] for index in range(0, len(lines), capacity)] or [[]]
    output_dir = Path(output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    paths = []
    for page_number, chunk in enumerate(chunks, start=1):
        image = Image.new("RGB", (PAGE_WIDTH, PAGE_HEIGHT), "white")
        draw = ImageDraw.Draw(image)
        if style != "plain":
            for y in range(90, PAGE_HEIGHT, 64):
                draw.line((0, y, PAGE_WIDTH, y), fill=(204, 220, 237), width=2)
            draw.line((margin_x if not area else x - 10, 0, margin_x if not area else x - 10, PAGE_HEIGHT), fill=(236, 166, 166), width=2)
        if style == "college":
            draw.rectangle((80, 56, PAGE_WIDTH - 80, 210), outline=(35, 76, 130), width=3)
            draw.text((PAGE_WIDTH // 2, 92), "ASSIGNMENT", fill=(30, 60, 110), font=_font(42), anchor="mm")
        y = start_y
        for line in chunk:
            draw.text((x, y), line, fill=INK, font=font)
            y += line_height
        output_path = output_dir / f"{file_id}-{page_number}.png"
        image.save(output_path, format="PNG", optimize=True)
        paths.append(output_path)
    return paths


def render_page(text, output_path, style="ruled"):
    """Compatibility helper used by callers that need only the first page."""
    output_path = Path(output_path)
    return render_pages(text, output_path.parent, output_path.stem, style)[0]
