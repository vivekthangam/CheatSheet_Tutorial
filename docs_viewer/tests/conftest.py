"""Shared pytest fixtures for docs_viewer tests."""

from __future__ import annotations

from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from docs_viewer.main import create_app


@pytest.fixture()
def sample_repo(tmp_path: Path) -> Path:
    """Create a temporary mini-repository with categorized markdown files."""
    (tmp_path / "README.md").write_text(
        "# Docs Hub Home\n\nWelcome to the engineering handbook.\n",
        encoding="utf-8",
    )
    py_dir = tmp_path / "systems-languages"
    py_dir.mkdir()
    (py_dir / "python_guide.md").write_text(
        "# Python Guide\n\n## Lists & Dicts\n\n```python\nnums = [x * 2 for x in range(5)]\n```\n",
        encoding="utf-8",
    )
    java_dir = tmp_path / "java-core"
    java_dir.mkdir()
    (java_dir / "java_guide.md").write_text(
        "# Java Internals\n\n## JVM Memory\n\nGarbage collection and Virtual Threads.\n",
        encoding="utf-8",
    )
    # Excluded directory should never be indexed
    ignored = tmp_path / "node_modules"
    ignored.mkdir()
    (ignored / "secret.md").write_text("# Should Not Appear\n", encoding="utf-8")
    return tmp_path


@pytest.fixture()
def client(sample_repo: Path) -> TestClient:
    """FastAPI TestClient backed by the temporary sample repository."""
    app = create_app(repo_root=sample_repo)
    return TestClient(app)
