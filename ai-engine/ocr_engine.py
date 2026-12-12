import shutil
import subprocess


def extract_text(image_path):
    """Use local Tesseract when installed; never silently return guessed text."""
    executable = shutil.which("tesseract")
    if executable is None:
        return {
            "available": False,
            "text": None,
            "message": "Tesseract is not installed. OCR was not run.",
        }
    result = subprocess.run(
        [executable, str(image_path), "stdout", "--psm", "6"],
        check=False,
        capture_output=True,
        text=True,
        timeout=30,
    )
    if result.returncode:
        raise RuntimeError(f"Tesseract failed: {result.stderr.strip()}")
    return {"available": True, "text": result.stdout.strip()}
