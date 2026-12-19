"""Configuration for the FastAPI Markdown Docs Viewer."""

from __future__ import annotations

import os
from pathlib import Path

EXCLUDED_DIRS: frozenset[str] = frozenset(
    {
        ".git",
        ".github",
        ".venv",
        "venv",
        "node_modules",
        ".vitepress",
        "__pycache__",
        ".pytest_cache",
        ".mypy_cache",
        ".ruff_cache",
        "dist",
        "build",
    }
)


def get_repo_root() -> Path:
    """Resolve the repository root directory containing markdown documentation."""
    env_root = os.environ.get("DOCS_REPO_ROOT")
    if env_root:
        return Path(env_root).resolve()
    # docs_viewer/src/docs_viewer/config.py -> up 4 levels to CheatSheet_Tutorial
    return Path(__file__).resolve().parents[3]
