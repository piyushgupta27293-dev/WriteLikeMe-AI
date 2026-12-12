import os
import re
import uuid
from pathlib import Path

from flask import Flask, jsonify, request, send_from_directory
from werkzeug.exceptions import RequestEntityTooLarge
from werkzeug.utils import secure_filename

from pdf_generator import build_pdf
from page_scanner import inspect_page, prepare_image
from text_renderer import render_pages

ROOT = Path(__file__).resolve().parent
UPLOAD_ROOT = Path(os.environ.get("WRITELIKEME_UPLOAD_DIR", ROOT.parent / "uploads"))
OUTPUT_ROOT = Path(os.environ.get("WRITELIKEME_OUTPUT_DIR", ROOT / "generated"))
ALLOWED_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp", ".pdf"}
UPLOAD_KINDS = {"handwriting", "college-pages", "assignments"}
MAX_CONTENT_LENGTH = 15 * 1024 * 1024

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = MAX_CONTENT_LENGTH
app.config["JSON_SORT_KEYS"] = False


@app.after_request
def add_local_cors_headers(response):
    origin = request.headers.get("Origin", "")
    if origin in {"http://localhost:8080", "http://127.0.0.1:8080", "null"}:
        response.headers["Access-Control-Allow-Origin"] = origin
        response.headers["Vary"] = "Origin"
        response.headers["Access-Control-Allow-Headers"] = "Content-Type"
        response.headers["Access-Control-Allow-Methods"] = "GET, POST, OPTIONS"
    return response


@app.errorhandler(RequestEntityTooLarge)
def request_too_large(_error):
    return jsonify(error="File is too large; maximum upload size is 15 MB."), 413


@app.get("/health")
def health():
    return jsonify(status="UP", service="WriteLikeMe AI Engine")


@app.route("/api/uploads/<kind>", methods=["OPTIONS"])
@app.post("/api/uploads/<kind>")
def upload_file(kind):
    if request.method == "OPTIONS":
        return "", 204
    if kind not in UPLOAD_KINDS:
        return jsonify(error="Unknown upload category."), 404
    upload = request.files.get("file")
    if upload is None or not upload.filename:
        return jsonify(error="Choose a file to upload."), 400

    original_name = secure_filename(upload.filename)
    suffix = Path(original_name).suffix.lower()
    if suffix not in ALLOWED_EXTENSIONS:
        return jsonify(error="Upload a PNG, JPG, WEBP, or PDF file."), 415

    content = upload.read(MAX_CONTENT_LENGTH + 1)
    if not content:
        return jsonify(error="The uploaded file is empty."), 400
    if len(content) > MAX_CONTENT_LENGTH:
        return jsonify(error="File is too large; maximum upload size is 15 MB."), 413
    if suffix == ".pdf" and not content.startswith(b"%PDF-"):
        return jsonify(error="The uploaded file is not a valid PDF."), 415

    folder = UPLOAD_ROOT / kind
    folder.mkdir(parents=True, exist_ok=True)
    file_id = uuid.uuid4().hex
    stored_name = file_id + suffix
    target = folder / stored_name
    target.write_bytes(content)
    response = {
        "id": file_id,
        "name": original_name,
        "kind": kind,
        "status": "stored",
        "note": "PDF page scanning is not enabled for PDFs; upload an image for image cleanup and layout inspection."
        if suffix == ".pdf" else "Image stored for processing.",
    }

    if suffix != ".pdf":
        try:
            clean_path = folder / (file_id + "-clean.png")
            prepare_image(target, clean_path)
            response["cleanPreviewUrl"] = f"/files/{kind}/{clean_path.name}"
            if kind == "college-pages":
                response["layout"] = inspect_page(clean_path)
        except ValueError as exc:
            target.unlink(missing_ok=True)
            return jsonify(error=str(exc)), 415

    return jsonify(response), 201


@app.route("/api/generate", methods=["OPTIONS"])
@app.post("/api/generate")
def generate_assignment():
    if request.method == "OPTIONS":
        return "", 204
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return jsonify(error="Send a JSON request body."), 400
    text = payload.get("text")
    if not isinstance(text, str) or not text.strip():
        return jsonify(error="Assignment text is required."), 400
    if len(text) > 20000:
        return jsonify(error="Assignment text cannot exceed 20,000 characters."), 400

    style = payload.get("pageStyle", "ruled")
    if style not in {"ruled", "plain", "margins", "college"}:
        return jsonify(error="Page style must be ruled, plain, margins, or college."), 400
    writing_area = payload.get("writingArea")
    if writing_area is not None:
        if not isinstance(writing_area, dict) or set(writing_area) != {"left", "top", "right", "bottom"}:
            return jsonify(error="Writing area must contain left, top, right, and bottom percentages."), 400
        if any(type(value) not in (int, float) or not 0 <= value <= 100 for value in writing_area.values()):
            return jsonify(error="Writing area percentages must be numbers from 0 to 100."), 400
        if writing_area["left"] >= writing_area["right"] or writing_area["top"] >= writing_area["bottom"]:
            return jsonify(error="Writing area left/top must be before right/bottom."), 400
    file_id = uuid.uuid4().hex
    OUTPUT_ROOT.mkdir(parents=True, exist_ok=True)
    pdf_path = OUTPUT_ROOT / f"{file_id}.pdf"
    try:
        page_paths = render_pages(text.strip(), OUTPUT_ROOT, file_id, style=style, writing_area=writing_area)
        build_pdf(page_paths, pdf_path)
    except (OSError, ValueError) as exc:
        app.logger.exception("Assignment generation failed")
        return jsonify(error="Could not generate the assignment page.", detail=str(exc)), 500

    return jsonify(
        id=file_id,
        previewUrl=f"/files/generated/{page_paths[0].name}",
        pdfUrl=f"/files/generated/{file_id}.pdf",
        pageCount=len(page_paths),
        pageUrls=[f"/files/generated/{path.name}" for path in page_paths],
        notice="Prototype rendering uses a cursive font; it does not yet learn or reproduce an individual's handwriting.",
    )


@app.get("/files/<category>/<path:filename>")
def serve_file(category, filename):
    roots = {"generated": OUTPUT_ROOT, **{kind: UPLOAD_ROOT / kind for kind in UPLOAD_KINDS}}
    if category not in roots or not re.fullmatch(r"[a-zA-Z0-9._-]+", filename):
        return jsonify(error="File not found."), 404
    return send_from_directory(roots[category], filename, as_attachment=False)


if __name__ == "__main__":
    app.run(host="127.0.0.1", port=int(os.environ.get("WRITELIKEME_PORT", "8000")))
