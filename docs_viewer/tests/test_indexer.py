"""Unit tests for DocsIndexer discovery, security, and search."""

from __future__ import annotations

from pathlib import Path

from docs_viewer.indexer import DocsIndexer


def test_indexer_discovers_only_non_excluded_markdown(sample_repo: Path) -> None:
    indexer = DocsIndexer(sample_repo)
    paths = [e.rel_path for e in indexer.entries]

    assert "README.md" in paths
    assert "systems-languages/python_guide.md" in paths
    assert "java-core/java_guide.md" in paths
    assert "node_modules/secret.md" not in paths
    assert len(paths) == 3


def test_sidebar_tree_puts_root_first(sample_repo: Path) -> None:
    indexer = DocsIndexer(sample_repo)
    tree = indexer.build_sidebar_tree()

    categories = list(tree.keys())
    assert categories[0] == "Root"
    assert "java-core" in categories
    assert "systems-languages" in categories


def test_sidebar_tree_orders_numbered_modules_logically(tmp_path: Path) -> None:
    py = tmp_path / "python-mastery"
    py.mkdir()
    (py / "10_numpy.md").write_text("# 10 NumPy\n", encoding="utf-8")
    (py / "02_collections.md").write_text("# 02 Collections\n", encoding="utf-8")
    (py / "00_README.md").write_text("# 00 Roadmap\n", encoding="utf-8")

    indexer = DocsIndexer(tmp_path)
    tree = indexer.build_sidebar_tree()
    paths = [e.rel_path for e in tree["python-mastery"]]
    assert paths == [
        "python-mastery/00_README.md",
        "python-mastery/02_collections.md",
        "python-mastery/10_numpy.md",
    ]


def test_resolve_safe_path_blocks_traversal(sample_repo: Path) -> None:
    indexer = DocsIndexer(sample_repo)

    assert indexer.resolve_safe_path("README.md") is not None
    assert indexer.resolve_safe_path("../outside.md") is None
    assert indexer.resolve_safe_path("systems-languages/../../etc/passwd") is None
    assert indexer.resolve_safe_path("does_not_exist.md") is None


def test_search_returns_ranked_hits_with_snippets(sample_repo: Path) -> None:
    indexer = DocsIndexer(sample_repo)

    hits = indexer.search("Virtual Threads")
    assert len(hits) == 1
    assert hits[0].rel_path == "java-core/java_guide.md"
    assert "Virtual Threads" in hits[0].snippet

    assert indexer.search("   ") == []
