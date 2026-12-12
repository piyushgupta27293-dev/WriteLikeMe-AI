from pathlib import Path

from reportlab.lib.pagesizes import A4
from reportlab.lib.utils import ImageReader
from reportlab.pdfgen import canvas


def build_pdf(image_paths, output_path):
    page = canvas.Canvas(str(output_path), pagesize=A4)
    width, height = A4
    for image_path in image_paths:
        page.drawImage(ImageReader(str(image_path)), 0, 0, width=width, height=height)
        page.showPage()
    page.save()
    return Path(output_path)
