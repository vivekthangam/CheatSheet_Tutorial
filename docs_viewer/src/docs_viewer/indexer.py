"""Markdown file discovery, sidebar tree construction, and full-text search."""

from __future__ import annotations

import re
from dataclasses import dataclass
from pathlib import Path

from .config import EXCLUDED_DIRS

HEADING_RE = re.compile(r"^#\s+(.+)$", re.MULTILINE)
NUM_PREFIX_RE = re.compile(r"^(\d+)[_-]")

# Logical learning-guide order for repository categories
CATEGORY_ORDER: tuple[str, ...] = (
    "Root",
    "python-mastery",
    "ai-algorithms",
    "java-core",
    "spring-framework",
    "interview_prep",
    "scenarios",
    "golang-mastery",
    "rust-mastery",
    "systems-languages",
    "frontend-mastery",
    "frontend-web",
    "databases-persistence",
    "messaging-distributed",
    "cloud-infrastructure",
    "devops-cicd-iac",
    "observability-sre",
    "security-identity",
    "testing-qa",
    "documentation-engines",
    "projects",
    "topics",
    "new",
    "interview_prep_generated",
    "communication-english",
    "code",
    "scripts",
    "pdf",
    "workout",
)

CATEGORY_LABELS: dict[str, str] = {
    "Root": "🏠 Start Here & Roadmaps",
    "python-mastery": "🐍 Python & AI/ML Mastery",
    "ai-algorithms": "🤖 AI, GenAI & Algorithms",
    "java-core": "☕ Core Java Internals",
    "spring-framework": "🍃 Spring & Microservices",
    "interview_prep": "🎯 Interview Curriculum",
    "scenarios": "🔥 Production Scenario Banks",
    "golang-mastery": "🐹 Golang Mastery",
    "rust-mastery": "🦀 Rust Mastery",
    "systems-languages": "⚙️ Systems Languages Hub",
    "frontend-mastery": "⚛️🅰️ Frontend Mastery (React/Angular/Vue/Pug)",
    "frontend-web": "🌐 Web, JS/TS & Protocols",
    "databases-persistence": "🗄️ Databases & Persistence",
    "messaging-distributed": "📨 Messaging & Distributed",
    "cloud-infrastructure": "☁️ Cloud & Kubernetes",
    "devops-cicd-iac": "🛠️ DevOps, CI/CD & IaC",
    "observability-sre": "📊 Observability & SRE",
    "security-identity": "🔐 Security & Identity",
    "testing-qa": "🧪 Testing & QA Automation",
    "documentation-engines": "📖 Documentation Engines",
    "projects": "🏗️ Hands-On Projects",
    "topics": "🔬 Deep-Dive Topic Labs",
    "new": "📦 Extended Roadmaps",
    "interview_prep_generated": "📝 Generated Interview Sets",
    "communication-english": "🗣️ Engineering Communication",
    "code": "💻 Code Snippets",
    "scripts": "🔧 Utility Scripts",
    "pdf": "📄 PDF Notes",
    "workout": "💪 Fitness & Focus",
}


def get_category_label(category: str) -> str:
    """Return a friendly, formatted label for a repository category folder."""
    return CATEGORY_LABELS.get(category, category.replace("-", " ").replace("_", " ").title())


@dataclass(frozen=True, slots=True)
class DocEntry:
    """Metadata for a single markdown file in the repository."""

    rel_path: str
    title: str
    category: str
    size_bytes: int


@dataclass(frozen=True, slots=True)
class SearchHit:
    """A single search match inside a markdown document."""

    rel_path: str
    title: str
    category: str
    line_number: int
    snippet: str
    score: int


def _extract_title(path: Path) -> str:
    """Read the first H1 heading from a markdown file, falling back to its stem."""
    try:
        with path.open("r", encoding="utf-8", errors="ignore") as f:
            head = f.read(4096)
        match = HEADING_RE.search(head)
        if match:
            title = match.group(1).strip()
            # Clean markdown links, inline code ticks, bold/italic markers, and trailing pipes
            title = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", title)
            title = title.replace("`", "").replace("**", "").replace("__", "").strip(" |:-")
            return title[:120]
    except OSError:
        pass
    return path.stem.replace("_", " ").strip() or path.name


def _is_excluded(rel_parts: tuple[str, ...]) -> bool:
    return any(part in EXCLUDED_DIRS or part.startswith(".") for part in rel_parts[:-1])


class DocsIndexer:
    """Indexes all markdown files under a repository root."""

    def __init__(self, repo_root: Path) -> None:
        self.repo_root = repo_root.resolve()
        self._entries: list[DocEntry] = []
        self._by_path: dict[str, DocEntry] = {}
        self.refresh()

    def refresh(self) -> None:
        """Scan the repository root for all .md files."""
        entries: list[DocEntry] = []
        for md_path in sorted(self.repo_root.rglob("*.md")):
            try:
                rel = md_path.relative_to(self.repo_root)
            except ValueError:
                continue
            if _is_excluded(rel.parts):
                continue
            rel_posix = rel.as_posix()
            category = rel.parts[0] if len(rel.parts) > 1 else "Root"
            entries.append(
                DocEntry(
                    rel_path=rel_posix,
                    title=_extract_title(md_path),
                    category=category,
                    size_bytes=md_path.stat().st_size,
                )
            )
        self._entries = entries
        self._by_path = {e.rel_path: e for e in entries}

    @property
    def entries(self) -> list[DocEntry]:
        return self._entries

    def get_entry(self, rel_path: str) -> DocEntry | None:
        normalized = rel_path.lstrip("/").replace("\\", "/")
        return self._by_path.get(normalized)

    def resolve_safe_path(self, rel_path: str) -> Path | None:
        """Resolve a user-supplied relative path safely inside repo_root."""
        cleaned = rel_path.lstrip("/").replace("\\", "/")
        if not cleaned or ".." in Path(cleaned).parts:
            return None
        candidate = (self.repo_root / cleaned).resolve()
        if not candidate.is_relative_to(self.repo_root):
            return None
        if not candidate.is_file() or candidate.suffix.lower() != ".md":
            return None
        return candidate

    def build_sidebar_tree(self) -> dict[str, list[DocEntry]]:
        """Group markdown entries by category in logical learning-guide order."""
        tree: dict[str, list[DocEntry]] = {}
        for entry in self._entries:
            tree.setdefault(entry.category, []).append(entry)

        def _entry_sort_key(entry: DocEntry) -> tuple[int, int, str]:
            name = Path(entry.rel_path).name.lower()
            if name in ("readme.md", "learning_path.md"):
                return (0, 0, entry.rel_path)
            m = NUM_PREFIX_RE.match(name)
            if m:
                return (1, int(m.group(1)), entry.rel_path)
            return (2, 0, entry.rel_path)

        for cat in tree:
            tree[cat].sort(key=_entry_sort_key)

        rank = {cat: idx for idx, cat in enumerate(CATEGORY_ORDER)}
        ordered_cats = sorted(tree.keys(), key=lambda c: (rank.get(c, 999), c))
        return {cat: tree[cat] for cat in ordered_cats}

    def search(self, query: str, limit: int = 30) -> list[SearchHit]:
        """Search titles, file paths, and full-text content across all markdown files."""
        q = query.strip()
        if not q:
            return []
        q_lower = q.lower()
        hits: list[SearchHit] = []

        for entry in self._entries:
            score = 0
            if q_lower in entry.title.lower():
                score += 10
            if q_lower in entry.rel_path.lower():
                score += 5

            file_path = self.repo_root / entry.rel_path
            matched_line = 1
            snippet = entry.title
            try:
                with file_path.open("r", encoding="utf-8", errors="ignore") as f:
                    for idx, line in enumerate(f, start=1):
                        if q_lower in line.lower():
                            score += 2
                            if snippet == entry.title:
                                matched_line = idx
                                snippet = line.strip()[:220]
                            # Cap per-file line scanning for speed once matched
                            if score >= 20:
                                break
            except OSError:
                continue

            if score > 0:
                hits.append(
                    SearchHit(
                        rel_path=entry.rel_path,
                        title=entry.title,
                        category=entry.category,
                        line_number=matched_line,
                        snippet=snippet,
                        score=score,
                    )
                )

        hits.sort(key=lambda h: (-h.score, h.rel_path))
        return hits[:limit]
