"""Markdown rendering with markdown-it-py and Pygments syntax highlighting."""

from __future__ import annotations

import html
import re
from dataclasses import dataclass

from markdown_it import MarkdownIt
from mdit_py_plugins.anchors import anchors_plugin
from mdit_py_plugins.tasklists import tasklists_plugin
from pygments import highlight
from pygments.formatters import HtmlFormatter
from pygments.lexers import TextLexer, get_lexer_by_name
from pygments.util import ClassNotFound


@dataclass(frozen=True, slots=True)
class TocItem:
    """Table of Contents heading item."""

    level: int
    text: str
    slug: str


@dataclass(frozen=True, slots=True)
class RenderedDoc:
    """Rendered HTML output and extracted metadata."""

    html: str
    toc: list[TocItem]


_HEADING_HTML_RE = re.compile(
    r'<h([1-3])\s+id="([^"]+)"[^>]*>(.*?)</h\1>',
    re.DOTALL,
)
_TAG_STRIP_RE = re.compile(r"<[^>]+>")


_ASCII_DIAGRAM_RE = re.compile(r"(┌|╔|\+---|\|.*\|.*─|──>|──►)")


def _highlight_code(code: str, lang: str, _attrs: str) -> str:
    """Highlight code blocks with Pygments, preserving Mermaid and styling ASCII diagrams in premium cards."""
    lang_clean = (lang or "").strip().lower()
    if lang_clean == "mermaid":
        escaped = html.escape(code)
        return (
            f'<div class="diagram-card">'
            f'<div class="diagram-header">'
            f'<span class="diagram-badge">◆ Architecture Diagram</span>'
            f'<div class="diagram-actions">'
            f'<button type="button" class="copy-btn" onclick="copyDiagram(this)">Copy Source</button>'
            f'<button type="button" class="copy-btn" onclick="expandDiagram(this)">⤢ Expand</button>'
            f'</div>'
            f'</div>'
            f'<div class="mermaid" data-source="{escaped}">{escaped}</div>'
            f'</div>\n'
        )

    if lang_clean in ("", "text", "ascii", "diagram") and _ASCII_DIAGRAM_RE.search(code):
        escaped = html.escape(code)
        return (
            f'<div class="diagram-card">'
            f'<div class="diagram-header">'
            f'<span class="diagram-badge">◆ System Blueprint</span>'
            f'<div class="diagram-actions">'
            f'<button type="button" class="copy-btn" onclick="copyAsciiDiagram(this)">Copy</button>'
            f'</div>'
            f'</div>'
            f'<pre class="ascii-diagram"><code>{escaped}</code></pre>'
            f'</div>\n'
        )

    try:
        lexer = get_lexer_by_name(lang_clean) if lang_clean else TextLexer()
    except ClassNotFound:
        lexer = TextLexer()

    formatter = HtmlFormatter(cssclass="highlight", wrapcode=True)
    highlighted = highlight(code, lexer, formatter)
    label = html.escape(lang_clean or "text")
    return (
        f'<div class="code-block-wrapper">'
        f'<div class="code-block-header">'
        f'<span class="code-lang">{label}</span>'
        f'<button type="button" class="copy-btn" onclick="copyCode(this)">Copy</button>'
        f"</div>"
        f"{highlighted}"
        f"</div>\n"
    )


def create_markdown_renderer() -> MarkdownIt:
    """Build a configured markdown-it-py instance with GFM tables, tasklists, anchors, and Pygments."""
    md = (
        MarkdownIt("commonmark", {"html": True, "linkify": True, "typographer": True, "highlight": _highlight_code})
        .enable(["table", "strikethrough"])
        .use(tasklists_plugin)
        .use(anchors_plugin, max_level=4, permalink=False)
    )
    return md


_MD_RENDERER = create_markdown_renderer()


def get_pygments_css(dark: bool = True) -> str:
    """Return Pygments CSS stylesheet for syntax highlighting."""
    style = "github-dark" if dark else "default"
    try:
        return HtmlFormatter(style=style).get_style_defs(".highlight")
    except ClassNotFound:
        return HtmlFormatter(style="monokai" if dark else "default").get_style_defs(".highlight")


def render_markdown(source: str) -> RenderedDoc:
    """Render raw markdown text into HTML and extract a Table of Contents."""
    rendered_html = _MD_RENDERER.render(source)
    toc: list[TocItem] = []
    for match in _HEADING_HTML_RE.finditer(rendered_html):
        level = int(match.group(1))
        slug = match.group(2)
        raw_text = _TAG_STRIP_RE.sub("", match.group(3)).strip()
        if raw_text:
            toc.append(TocItem(level=level, text=html.unescape(raw_text), slug=slug))
    return RenderedDoc(html=rendered_html, toc=toc)
