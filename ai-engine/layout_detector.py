from page_scanner import inspect_page


def detect_layout(image_path):
    """Estimate a default writable area. This is a starting point, not CV detection."""
    result = inspect_page(image_path)
    result["method"] = "page-proportion heuristic"
    return result
