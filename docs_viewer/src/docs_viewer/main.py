"""FastAPI application for browsing, searching, and rendering repository markdown docs."""

from __future__ import annotations

from pathlib import Path

import uvicorn
from fastapi import FastAPI, HTTPException, Query, Request
from fastapi.responses import HTMLResponse, PlainTextResponse
from fastapi.templating import Jinja2Templates

from .config import get_repo_root
from .indexer import DocsIndexer, get_category_label
from .renderer import get_pygments_css, render_markdown

TEMPLATES_DIR = Path(__file__).resolve().parent / "templates"


def create_app(repo_root: Path | None = None) -> FastAPI:
    """Create and configure the FastAPI Docs Viewer application."""
    root = (repo_root or get_repo_root()).resolve()
    indexer = DocsIndexer(root)
    templates = Jinja2Templates(directory=str(TEMPLATES_DIR))

    pygments_dark_css = get_pygments_css(dark=True)
    pygments_light_css = get_pygments_css(dark=False)

    app = FastAPI(
        title="CheatSheet Tutorial Docs Viewer",
        description="Browse, search, and render all markdown documentation with markdown-it-py & Pygments.",
        version="0.1.0",
    )
    app.state.indexer = indexer

    def _render_doc_page(request: Request, rel_path: str) -> HTMLResponse:
        resolved = indexer.resolve_safe_path(rel_path)
        if resolved is None:
            raise HTTPException(status_code=404, detail=f"Markdown file not found: {rel_path}")
        entry = indexer.get_entry(rel_path)
        raw_md = resolved.read_text(encoding="utf-8", errors="replace")
        rendered = render_markdown(raw_md)
        return templates.TemplateResponse(
            request=request,
            name="layout.html",
            context={
                "mode": "doc",
                "page_title": entry.title if entry else resolved.stem,
                "current_path": entry.rel_path if entry else rel_path,
                "current_category": entry.category if entry else "Root",
                "total_docs": len(indexer.entries),
                "sidebar_tree": indexer.build_sidebar_tree(),
                "category_label": get_category_label,
                "doc_html": rendered.html,
                "toc": rendered.toc,
                "search_query": "",
                "search_results": [],
                "pygments_dark_css": pygments_dark_css,
                "pygments_light_css": pygments_light_css,
            },
        )

    @app.get("/", response_class=HTMLResponse)
    def home(request: Request) -> HTMLResponse:
        """Render README.md (or the first available markdown file) at root."""
        default_doc = "README.md"
        if indexer.get_entry(default_doc) is None:
            if not indexer.entries:
                raise HTTPException(status_code=404, detail="No markdown files found in repository.")
            default_doc = indexer.entries[0].rel_path
        return _render_doc_page(request, default_doc)

    @app.get("/view/{file_path:path}", response_class=HTMLResponse)
    def view_doc(request: Request, file_path: str) -> HTMLResponse:
        """Render any markdown document in the repository."""
        return _render_doc_page(request, file_path)

    @app.get("/visualizer", response_class=HTMLResponse)
    def visualizer(request: Request) -> HTMLResponse:
        """Render the interactive DSA & Sorting Algorithm visual animator."""
        return templates.TemplateResponse(request=request, name="visualizer.html", context={})

    @app.get("/search", response_class=HTMLResponse)
    def search_page(
        request: Request,
        q: str = Query(default="", max_length=200),
    ) -> HTMLResponse:
        """Render full-text search results page."""
        results = indexer.search(q, limit=40) if q.strip() else []
        return templates.TemplateResponse(
            request=request,
            name="layout.html",
            context={
                "mode": "search",
                "page_title": f"Search: {q}" if q else "Search",
                "current_path": "",
                "current_category": "",
                "total_docs": len(indexer.entries),
                "sidebar_tree": indexer.build_sidebar_tree(),
                "category_label": get_category_label,
                "doc_html": "",
                "toc": [],
                "search_query": q,
                "search_results": results,
                "pygments_dark_css": pygments_dark_css,
                "pygments_light_css": pygments_light_css,
            },
        )

    @app.get("/api/health")
    def health() -> dict[str, object]:
        """Health check and repository index statistics."""
        return {
            "status": "ok",
            "repo_root": str(indexer.repo_root),
            "total_files": len(indexer.entries),
        }

    @app.get("/api/files")
    def list_files() -> dict[str, object]:
        """Return all indexed markdown files and the categorized sidebar tree."""
        tree = indexer.build_sidebar_tree()
        return {
            "total": len(indexer.entries),
            "categories": {
                cat: [
                    {"rel_path": item.rel_path, "title": item.title, "size_bytes": item.size_bytes}
                    for item in items
                ]
                for cat, items in tree.items()
            },
        }

    @app.post("/api/refresh")
    def refresh_index() -> dict[str, object]:
        """Re-scan the repository for newly added or modified markdown files."""
        indexer.refresh()
        return {"status": "refreshed", "total_files": len(indexer.entries)}

    @app.get("/api/search")
    def api_search(
        q: str = Query(..., min_length=1, max_length=200),
        limit: int = Query(default=30, ge=1, le=100),
    ) -> dict[str, object]:
        """Full-text search across all repository markdown files."""
        hits = indexer.search(q, limit=limit)
        return {
            "query": q,
            "count": len(hits),
            "results": [
                {
                    "rel_path": h.rel_path,
                    "title": h.title,
                    "category": h.category,
                    "line_number": h.line_number,
                    "snippet": h.snippet,
                    "score": h.score,
                }
                for h in hits
            ],
        }

    @app.get("/api/raw/{file_path:path}", response_class=PlainTextResponse)
    def raw_file(file_path: str) -> PlainTextResponse:
        """Return raw markdown file content safely."""
        resolved = indexer.resolve_safe_path(file_path)
        if resolved is None:
            raise HTTPException(status_code=404, detail=f"Markdown file not found: {file_path}")
        return PlainTextResponse(
            content=resolved.read_text(encoding="utf-8", errors="replace"),
            media_type="text/markdown; charset=utf-8",
        )

    return app


app = create_app()


def run() -> None:
    """CLI entrypoint for launching the FastAPI server."""
    uvicorn.run("docs_viewer.main:app", host="127.0.0.1", port=8000, reload=True)
