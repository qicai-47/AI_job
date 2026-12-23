from pathlib import Path

import fitz
import pytest

from ai.handler.file_handler import pdf_loader


def _make_pdf(path: Path, pages: list[str]) -> None:
    doc = fitz.open()
    for text in pages:
        page = doc.new_page()
        page.insert_text((72, 72), text)
    doc.save(path)
    doc.close()


def test_pdf_loader_reads_text_after_document_is_closed(tmp_path):
    pdf = tmp_path / "policy.pdf"
    _make_pdf(pdf, ["Refund policy: seven days", "Warranty: twelve months"])

    text = pdf_loader(str(pdf))

    assert "Refund policy: seven days" in text
    assert "Warranty: twelve months" in text


def test_pdf_loader_handles_single_page(tmp_path):
    pdf = tmp_path / "single.pdf"
    _make_pdf(pdf, ["only page"])
    assert "only page" in pdf_loader(str(pdf))


def test_pdf_loader_raises_for_missing_file(tmp_path):
    with pytest.raises(Exception):
        pdf_loader(str(tmp_path / "missing.pdf"))
