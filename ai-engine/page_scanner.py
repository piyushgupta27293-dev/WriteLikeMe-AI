from pathlib import Path

from PIL import Image, ImageEnhance, ImageOps


def prepare_image(source: str | Path, destination: str | Path) -> Path:
    """Normalize an uploaded page image for viewing and downstream OCR."""
    try:
        with Image.open(source) as image:
            image = ImageOps.exif_transpose(image).convert("RGB")
            image.thumbnail((2400, 3200))
            image = ImageOps.autocontrast(image, cutoff=1)
            image = ImageEnhance.Contrast(image).enhance(1.12)
            image.save(destination, format="PNG", optimize=True)
    except (OSError, Image.DecompressionBombError) as exc:
        raise ValueError("The uploaded image could not be decoded safely.") from exc
    return Path(destination)


def inspect_page(source: str | Path) -> dict:
    """Return a conservative page estimate; the user must confirm the writing region."""
    with Image.open(source) as image:
        width, height = image.size
    return {
        "width": width,
        "height": height,
        "writingArea": {
            "left": round(width * 0.1),
            "top": round(height * 0.18),
            "right": round(width * 0.9),
            "bottom": round(height * 0.94),
        },
        "confidence": "low",
        "requiresUserConfirmation": True,
    }
