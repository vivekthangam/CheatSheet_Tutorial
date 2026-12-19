"""Unit tests for markdown-it-py + Pygments rendering and TOC extraction."""

from __future__ import annotations

from docs_viewer.renderer import get_pygments_css, render_markdown


def test_render_markdown_highlights_python_with_pygments() -> None:
    md = "# Title\n\n```python\ndef add(a: int, b: int) -> int:\n    return a + b\n```\n"
    rendered = render_markdown(md)

    assert '<div class="highlight">' in rendered.html
    assert "code-block-wrapper" in rendered.html
    assert len(rendered.toc) == 1
    assert rendered.toc[0].text == "Title"


def test_render_markdown_handles_unknown_language_and_mermaid() -> None:
    md = "```unknownlang99\nfoo bar\n```\n\n```mermaid\ngraph TD;\n  A-->B;\n```\n"
    rendered = render_markdown(md)

    assert "foo bar" in rendered.html
    assert 'class="mermaid"' in rendered.html
    assert 'class="diagram-card"' in rendered.html
    assert "graph TD;" in rendered.html


def test_render_markdown_tables_and_tasklists() -> None:
    md = "| Col1 | Col2 |\n| :--- | :--- |\n| A | B |\n\n- [x] Done\n- [ ] Todo\n"
    rendered = render_markdown(md)

    assert "<table>" in rendered.html
    assert "task-list-item" in rendered.html


def test_pygments_css_generation() -> None:
    dark_css = get_pygments_css(dark=True)
    light_css = get_pygments_css(dark=False)

    assert ".highlight" in dark_css
    assert ".highlight" in light_css
