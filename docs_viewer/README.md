# FastAPI Markdown Docs Viewer

A fast, self-contained **FastAPI** documentation portal that indexes, searches, and renders **all `.md` files** in the `CheatSheet_Tutorial` repository using **`markdown-it-py`** and **`Pygments`**.

## Features
- **All Repo Docs**: Automatically discovers and categorizes every `.md` file across all folders.
- **Rich UI**: Collapsible categorized sidebar, per-page Table of Contents, dark/light mode, copy-code buttons, and Mermaid diagram support.
- **Syntax Highlighting**: Server-side code highlighting via `Pygments` + `markdown-it-py`.
- **Full-Text Search**: Fast title + content search with line numbers and snippets (`GET /search` and `GET /api/search`).
- **REST API**:
  - `GET /` — Home (`README.md`)
  - `GET /view/{file_path}` — Render any markdown file
  - `GET /search?q=...` — Search UI
  - `GET /api/health` — Health & file count
  - `GET /api/files` — JSON list & tree of all `.md` files
  - `GET /api/search?q=...` — JSON search results
  - `GET /api/raw/{file_path}` — Raw markdown file

## Quick Start

```powershell
cd docs_viewer
python -m venv .venv
.venv\Scripts\activate
pip install -e ".[dev]"
uvicorn docs_viewer.main:app --reload --port 8000
```

Open `http://127.0.0.1:8000` in your browser (or `http://127.0.0.1:8000/docs` for Swagger UI).

## Running Tests

```powershell
pytest -v
```
