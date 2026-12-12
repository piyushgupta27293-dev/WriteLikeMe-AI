import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from PIL import Image

import main


class EngineApiTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        root = Path(self.temp_dir.name)
        self.upload_root = root / "uploads"
        self.output_root = root / "generated"
        self.upload_patch = patch.object(main, "UPLOAD_ROOT", self.upload_root)
        self.output_patch = patch.object(main, "OUTPUT_ROOT", self.output_root)
        self.upload_patch.start()
        self.output_patch.start()
        self.client = main.app.test_client()

    def tearDown(self):
        self.upload_patch.stop()
        self.output_patch.stop()
        self.temp_dir.cleanup()

    def test_health(self):
        response = self.client.get("/health")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json["status"], "UP")

    def test_generation_creates_downloadable_png_and_pdf(self):
        response = self.client.post(
            "/api/generate",
            json={"text": "My assignment text", "pageStyle": "ruled"},
        )
        self.assertEqual(response.status_code, 200)
        payload = response.json
        self.assertIn("does not yet learn", payload["notice"])
        preview = self.client.get(payload["previewUrl"])
        pdf = self.client.get(payload["pdfUrl"])
        self.assertEqual(preview.status_code, 200)
        self.assertEqual(pdf.status_code, 200)
        preview.close()
        pdf.close()

    def test_long_assignment_is_split_across_pages(self):
        response = self.client.post(
            "/api/generate",
            json={"text": "A long assignment sentence. " * 400, "pageStyle": "plain"},
        )
        self.assertEqual(response.status_code, 200)
        self.assertGreater(response.json["pageCount"], 1)
        self.assertEqual(len(response.json["pageUrls"]), response.json["pageCount"])

    def test_generation_rejects_empty_text_and_unknown_style(self):
        self.assertEqual(self.client.post("/api/generate", json={"text": " "}).status_code, 400)
        self.assertEqual(
            self.client.post("/api/generate", json={"text": "hello", "pageStyle": "unknown"}).status_code,
            400,
        )

    def test_generation_rejects_invalid_writing_area(self):
        response = self.client.post(
            "/api/generate",
            json={
                "text": "hello",
                "pageStyle": "college",
                "writingArea": {"left": 80, "top": 10, "right": 20, "bottom": 90},
            },
        )
        self.assertEqual(response.status_code, 400)

    def test_upload_rejects_non_image_payload(self):
        response = self.client.post(
            "/api/uploads/handwriting",
            data={"file": (io.BytesIO(b"not an image"), "sample.png")},
            content_type="multipart/form-data",
        )
        self.assertEqual(response.status_code, 415)

    def test_upload_normalizes_valid_image_and_reports_manual_review(self):
        image_bytes = io.BytesIO()
        Image.new("RGB", (100, 160), "white").save(image_bytes, format="PNG")
        image_bytes.seek(0)
        response = self.client.post(
            "/api/uploads/college-pages",
            data={"file": (image_bytes, "college.png")},
            content_type="multipart/form-data",
        )
        self.assertEqual(response.status_code, 201)
        layout = response.json["layout"]
        self.assertTrue(layout["requiresUserConfirmation"])
        self.assertEqual(layout["confidence"], "low")
        preview = self.client.get(response.json["cleanPreviewUrl"])
        self.assertEqual(preview.status_code, 200)
        preview.close()

    def test_cors_preflight_succeeds_for_local_frontend(self):
        response = self.client.options(
            "/api/generate",
            headers={"Origin": "http://localhost:8080"},
        )
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.headers["Access-Control-Allow-Origin"], "http://localhost:8080")


if __name__ == "__main__":
    unittest.main()
