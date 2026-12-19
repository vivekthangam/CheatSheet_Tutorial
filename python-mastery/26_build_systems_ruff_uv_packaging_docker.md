| [🏠 Back to Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 25: DSA in Python](25_dsa_in_python_complete_guide.md) | [➡️ Module 27: Unit Testing, Pytest & Mocking](27_unit_testing_pytest_and_mocking.md) |
| :--- | :--- | :--- |

# 📦 Module 26: Build Systems, `uv`, `Ruff`, `mypy`/`pyright`, Packaging & Multi-Stage Docker

## Detailed Plain-English Explanation (Start Here!)

Modern Python tooling has become dramatically simpler and faster. Here is what each tool in this module does in plain everyday language:

* **What is `pyproject.toml`?** It is the single standard configuration file at the root of every modern Python project. Instead of juggling `setup.py`, `requirements.txt`, and multiple tool configs, `pyproject.toml` holds your project name, version, dependencies, and settings for linters/type-checkers in one clean file.
* **What is `uv`?** `uv` is an ultra-fast, all-in-one Python package and project manager (written in Rust). It installs Python versions, creates isolated virtual environments (`.venv`), resolves and locks exact package versions (`uv.lock`), and runs your code—10x to 100x faster than legacy `pip` + `venv`.
* **What are Wheels (`.whl`)?** A **wheel** (`.whl` file) is a pre-built, ready-to-install Python package (just a ZIP archive with a special naming convention). Installing a wheel skips compiling C/C++ extensions on your machine, making installs nearly instant compared to raw source archives (`.tar.gz`).
* **What is AST Linting (`Ruff`)?** Instead of checking your code with slow regexes, **Ruff** parses your Python code into an **Abstract Syntax Tree (AST)**—a structured tree of your program's grammar—and checks hundreds of bug, style, and security rules in milliseconds, plus auto-formats your code.
* **What are `mypy` and `pyright`?** Python is dynamically typed at runtime, meaning type mismatches only crash when that line executes. Static type checkers (`mypy` and `pyright`) read your type hints (`def add(a: int, b: int) -> int:`) *before* you run the code and catch type bugs early.
* **Why `src/` layout and Multi-Stage Docker?** Putting your package inside `src/<package_name>/` prevents accidentally importing local uninstalled files during tests. A **multi-stage Docker build** installs `uv` and builds your dependencies in a temporary "builder" container, then copies only the lean `.venv` and app code into a tiny final image.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of virtual environments, `sys.path`, and packaging internals.

## For Java Developers

If you are coming from Java and are used to **Maven (`pom.xml`)**, **Gradle (`build.gradle.kts`)**, **Checkstyle/SpotBugs**, and **Jib/multi-stage JDK Dockerfiles**, this module maps each JVM tool directly to its modern Python equivalent (`pom.xml` $\to$ `pyproject.toml`, `mvn`/`gradle` $\to$ `uv`, `.jar` $\to$ `.whl`, Checkstyle/Spotless $\to$ `ruff`, `javac` type checking $\to$ `mypy`/`pyright`).

---

## 📑 Table of Contents

1. [The Evolution of Python Packaging & Build Systems](#1-the-evolution-of-python-packaging--build-systems)
2. [Maven / Gradle vs. Modern Python Tooling Comparison](#2-maven--gradle-vs-modern-python-tooling-comparison)
3. [Without-Library (Manual `venv` + `pip` + `PYTHONPATH`) vs. With-Library (`uv`)](#3-without-library-manual-venv--pip--pythonpath-vs-with-library-uv)
4. [`pyproject.toml` (PEP 517, PEP 518, PEP 621) Deep Dive](#4-pyprojecttoml-pep-517-pep-518-pep-621-deep-dive)
5. [`uv` vs. `Poetry` vs. `Hatch`](#5-uv-vs-poetry-vs-hatch)
6. [`src/` Layout vs. Flat Layout & Import Internals](#6-src-layout-vs-flat-layout--import-internals)
7. [`Ruff`: Rust-Powered AST Linter & Formatter](#7-ruff-rust-powered-ast-linter--formatter)
8. [Static Type Checking: `mypy` & `pyright` Strict Mode](#8-static-type-checking-mypy--pyright-strict-mode)
9. [Internals: Wheels (`.whl`), Source Distributions (`.tar.gz`), `sys.path` & `pyvenv.cfg`](#9-internals-wheels-whl-source-distributions-tar-gz-syspath--pyvenvcfg)
10. [Production Multi-Stage `uv` Dockerfiles](#10-production-multi-stage-uv-dockerfiles)
11. [Performance Benchmarks (`pip` vs `uv`, `flake8+black+isort` vs `ruff`)](#11-performance-benchmarks-pip-vs-uv-flake8blackisort-vs-ruff)
12. [Final Real-Time Production Project: Complete Microservice Packaging, CI & Docker Blueprint](#12-final-real-time-production-project-complete-microservice-packaging-ci--docker-blueprint)

---

## 1. The Evolution of Python Packaging & Build Systems

In Java, Maven (`pom.xml`) and Gradle (`build.gradle.kts`) standardized dependency resolution, build lifecycles, and artifact packaging (`.jar`/`.war`) decades ago. Historically, Python had a fragmented ecosystem (`setup.py`, `requirements.txt`, `Pipfile`, `setup.cfg`, `conda`, `pip-tools`).

**Modern Python (2024–2026) has converged on clear PEP standards and Rust-powered tooling:**

1. **PEP 518 & PEP 517:** Replaced arbitrary executable `setup.py` scripts with declarative `pyproject.toml` and standardized build backends (`hatchling`, `setuptools`, `uv_build`, `maturin`).
2. **PEP 621:** Standardized `[project]` metadata (`name`, `version`, `dependencies`, `[project.optional-dependencies]`, `[project.scripts]`).
3. **PEP 735:** Standardized `[dependency-groups]` for non-published dev/test dependencies.
4. **`uv` (by Astral):** A single Rust binary replacing `pip`, `pip-tools`, `virtualenv`, `pyenv`, and `pipx` — 10–100x faster, with deterministic cross-platform `uv.lock` files.
5. **`ruff` (by Astral):** A single Rust binary replacing `flake8`, `isort`, `black`, `pyupgrade`, and `bandit` — linting & formatting thousands of files in milliseconds.

---

## 2. Maven / Gradle vs. Modern Python Tooling Comparison

| Concept | Java (Maven / Gradle) | Legacy Python | Modern Python (2026 Standard) |
| :--- | :--- | :--- | :--- |
| **Project Manifest** | `pom.xml` / `build.gradle.kts` | `setup.py` + `requirements.txt` | `pyproject.toml` (PEP 621) |
| **Lockfile** | `gradle.lockfile` / Maven Enforcer | `pip freeze > requirements.txt` | `uv.lock` (cross-platform TOML) |
| **Build & Dep Manager** | `mvn` / `./gradlew` | `python -m venv` + `pip` | `uv` (`uv sync`, `uv run`, `uv build`) |
| **JDK Version Manager** | SDKMAN! / Gradle Toolchains | `pyenv` / OS packages | `uv python install 3.12` |
| **Global CLI Runner** | `jbang` | `pipx` | `uvx` (`uv tool run`) |
| **Artifact Format** | `.jar` (bytecode) / `.tar.gz` | `.egg` (deprecated) | `.whl` (Wheel) + `.tar.gz` (`sdist`) |
| **Source Layout** | `src/main/java` + `src/test/java` | Flat root package | `src/<pkg_name>/` + `tests/` |
| **Linter & Formatter** | Checkstyle, SpotBugs, Spotless | `flake8` + `isort` + `black` | `ruff check` + `ruff format` |
| **Static Type Checker** | `javac` (built-in) | None / runtime `TypeError` | `mypy --strict` or `pyright` |
| **Artifact Registry** | Maven Central / Nexus / Artifactory | PyPI (`upload.pypi.org`) | PyPI / AWS CodeArtifact / Artifactory |

---

## 3. Without-Library (Manual `venv` + `pip` + `PYTHONPATH`) vs. With-Library (`uv`)

Understanding the manual mechanism helps you debug CI/CD and container path issues when tools fail.

### 3.1 Without-Library: Manual `venv` + `pip` + `PYTHONPATH`

* **Input:** Python interpreter + `requirements.txt`
* **Output:** Isolated virtual environment directory `.venv/` with installed packages.
* **Pain Points:**
  * No automatic lockfile (transitive dependency drift between dev & prod).
  * Must manually activate `.venv` or prefix every command with `.venv/bin/python`.
  * Must manually set `PYTHONPATH=src` if package isn't installed in editable mode (`pip install -e .`).

```bash
# 1. Create virtual environment manually using stdlib `venv`
python -m venv .venv

# 2. Activate (Linux/macOS vs Windows PowerShell)
# Linux/macOS: source .venv/bin/activate
# Windows PS:  .\.venv\Scripts\Activate.ps1

# 3. Upgrade pip and install dependencies + editable local package
python -m pip install --upgrade pip
pip install -r requirements.txt
pip install -e .  # Installs local package in editable mode via .pth file

# 4. Or manually override PYTHONPATH without editable install:
# Linux/macOS: PYTHONPATH=src python -m my_app.main
# Windows PS:  $env:PYTHONPATH="src"; python -m my_app.main
```

### 3.2 With-Library: `uv` (Zero-Friction Project Lifecycle)

* **Input:** `pyproject.toml`
* **Output:** Deterministic `uv.lock`, `.venv/`, and managed Python runtime.

```bash
# 1. Initialize a new src-layout application or library
uv init --package my-service
cd my-service

# 2. Pin Python version (downloads standalone CPython build if missing!)
uv python pin 3.12

# 3. Add runtime and dev dependencies (updates pyproject.toml + uv.lock + .venv)
uv add fastapi pydantic httpx
uv add --dev pytest ruff mypy

# 4. Run any command inside the managed venv WITHOUT activating it
uv run pytest
uv run ruff check .
uv run mypy src

# 5. Reproducible CI/CD install (fails if uv.lock is out of sync with pyproject.toml)
uv sync --frozen --no-dev
```

---

## 4. `pyproject.toml` (PEP 517, PEP 518, PEP 621) Deep Dive

Think of `pyproject.toml` as **`pom.xml` + `checkstyle.xml` + `tsconfig.json`** unified in a single TOML file.

```toml
# ============================================================================
# 1. PEP 517 / 518: Build System (equivalent to Maven's <build><plugins>)
# ============================================================================
[build-system]
requires = ["hatchling>=1.25.0"]
build-backend = "hatchling.build"

# ============================================================================
# 2. PEP 621: Core Project Metadata (equivalent to Maven's GAV + <dependencies>)
# ============================================================================
[project]
name = "order-analytics-service"
version = "0.4.0"
description = "High-throughput order analytics microservice"
readme = "README.md"
requires-python = ">=3.11,<3.14"
license = { text = "MIT" }
authors = [{ name = "Platform Engineering", email = "platform@example.com" }]
keywords = ["fastapi", "analytics", "polars"]
classifiers = [
    "Programming Language :: Python :: 3.12",
    "Typing :: Typed",
]

# Runtime dependencies (like Maven <scope>compile</scope>)
dependencies = [
    "fastapi>=0.115.0,<1.0.0",
    "pydantic>=2.9.0,<3.0.0",
    "pydantic-settings>=2.5.0,<3.0.0",
    "uvicorn[standard]>=0.32.0",
    "httpx>=0.27.0",
]

# Optional extras: `pip install order-analytics-service[ml]`
[project.optional-dependencies]
ml = [
    "numpy>=2.1.0",
    "scikit-learn>=1.5.0",
]

# CLI entrypoints (like Maven Shade Main-Class -> creates executable binary in .venv/bin/)
[project.scripts]
analytics-cli = "order_analytics.cli:app"

# ============================================================================
# 3. PEP 735: Dependency Groups (not published to PyPI; like Maven <scope>test</scope>)
# ============================================================================
[dependency-groups]
dev = [
    "pytest>=8.3.0",
    "pytest-asyncio>=0.24.0",
    "pytest-cov>=6.0.0",
    "ruff>=0.7.0",
    "mypy>=1.13.0",
]

# ============================================================================
# 4. Build Backend Configuration (src/ layout discovery)
# ============================================================================
[tool.hatch.build.targets.wheel]
packages = ["src/order_analytics"]

# ============================================================================
# 5. Tool Configurations (Ruff, Mypy, Pytest)
# ============================================================================
[tool.ruff]
target-version = "py312"
line-length = 100
src = ["src", "tests"]

[tool.ruff.lint]
select = [
    "E",    # pycodestyle errors
    "W",    # pycodestyle warnings
    "F",    # pyflakes (unused imports, undefined names)
    "I",    # isort (import sorting)
    "B",    # flake8-bugbear (common Python footguns)
    "UP",   # pyupgrade (modernize syntax for Python 3.12+)
    "SIM",  # flake8-simplify
    "S",    # flake8-bandit (security checks)
    "RUF",  # Ruff-specific rules
]
ignore = ["E501"]  # Let ruff format handle line length

[tool.ruff.lint.per-file-ignores]
"tests/**/*.py" = ["S101"]  # Allow `assert` statements in pytest files

[tool.mypy]
python_version = "3.12"
strict = true
warn_return_any = true
warn_unused_configs = true
plugins = ["pydantic.mypy"]

[tool.pytest.ini_options]
testpaths = ["tests"]
addopts = "-ra -q --strict-markers"
asyncio_mode = "auto"
```

---

## 5. `uv` vs. `Poetry` vs. `Hatch`

| Feature | `uv` (Astral) | `Poetry` | `Hatch` (PyPA) |
| :--- | :--- | :--- | :--- |
| **Implementation Language** | Rust | Python | Python |
| **Speed (Cold Resolve + Install)** | **10–100x faster** (1–2s) | Slow (15–45s) | Fast (uses `uv` or `pip` backend) |
| **PEP 621 Compliance** | Full native support | Added in Poetry 2.0 | Full native support |
| **Lockfile** | `uv.lock` (cross-platform) | `poetry.lock` | No native lockfile (uses `pip-compile`/`uv`) |
| **Python Version Management** | Built-in (`uv python install`) | No (needs `pyenv`) | Built-in (`hatch python install`) |
| **Monorepo / Workspaces** | `[tool.uv.workspace]` | Via path dependencies | Via environments/matrix |
| **Best Use Case** | **Default for 95% of new projects & CI/CD** | Legacy teams already on Poetry | Library authors needing multi-Python test matrices |

---

## 6. `src/` Layout vs. Flat Layout & Import Internals

### 6.1 Directory Comparison

```text
# FLAT LAYOUT (Avoid for libraries & larger apps)
my_project/
├── pyproject.toml
├── my_pkg/
│   └── __init__.py
└── tests/
    └── test_core.py

# SRC LAYOUT (Production Standard — like Java's src/main/java)
my_project/
├── pyproject.toml
├── uv.lock
├── src/
│   └── my_pkg/
│       ├── __init__.py
│       ├── py.typed        # PEP 561 marker: tells mypy/pyright this package has type hints
│       └── core.py
└── tests/
    └── test_core.py
```

### 6.2 Why `src/` Layout Prevents Subtle Bugs

In Python, `python -m pytest` prepends the current working directory (`.`) to `sys.path[0]`:
* **With Flat Layout:** `import my_pkg` imports directly from `./my_pkg` in your working tree—even if you forgot to include a data file in `pyproject.toml` or forgot to install the package! Your tests pass locally, then **fail in production** after `pip install my_pkg.whl`.
* **With `src/` Layout:** `./my_pkg` does not exist at the root! `import my_pkg` **forces** Python to import the *actually installed* package inside `.venv/lib/python3.12/site-packages/my_pkg`, guaranteeing your packaging metadata (`pyproject.toml`) is tested every time `pytest` runs.

---

## 7. `Ruff`: Rust-Powered AST Linter & Formatter

### 7.1 Description & Architecture

`Ruff` parses Python source into an Abstract Syntax Tree (AST) in Rust using zero-copy tokenizers and runs 800+ lint rules in parallel across CPU cores via `rayon`. It replaces:
* `flake8` + `flake8-bugbear` + `flake8-comprehensions` + `flake8-bandit`
* `isort` (import sorting)
* `black` (opinionated code formatting)
* `pyupgrade` (modernizing `List[int]` $\to$ `list[int]`, `Optional[X]` $\to$ `X | None`)

### 7.2 Essential Ruff Commands & Rule Examples

```bash
# Lint all files and auto-fix safe issues (unused imports, sorted imports, modern types)
uv run ruff check --fix .

# Check formatting without modifying files (ideal for CI)
uv run ruff format --check .

# Apply formatting
uv run ruff format .

# Explain any rule code (e.g., B006 mutable default argument!)
uv run ruff rule B006
```

**Example of Ruff catching a classic Python footgun (`B006` — Mutable Default Argument):**

```python
# BAD (Ruff flags B006: Do not use mutable data structures for argument defaults)
def add_item_bad(item: str, target: list[str] = []) -> list[str]:
    target.append(item)
    return target


# GOOD (Ruff-clean: None sentinel + explicit initialization)
def add_item_good(item: str, target: list[str] | None = None) -> list[str]:
    if target is None:
        target = []
    target.append(item)
    return target
```

---

## 8. Static Type Checking: `mypy` & `pyright` Strict Mode

Java developers rely on `javac` to catch type errors before runtime. In Python, type hints are **ignored at runtime** by CPython unless checked statically by **`mypy`** or **`pyright`** (or validated at runtime by Pydantic).

### 8.1 `mypy` vs. `pyright`

| Dimension | `mypy` | `pyright` (Microsoft / Pylance) |
| :--- | :--- | :--- |
| **Language** | Python (compiled via `mypyc`) | TypeScript / Node.js (or `basedpyright`) |
| **Speed** | Moderate (daemon `dmypy` helps) | **Very Fast** (powers VS Code Pylance) |
| **Type Narrowing** | Good | **Best-in-class** control-flow narrowing |
| **Plugin Ecosystem** | Mature (`pydantic.mypy`, `sqlalchemy`) | Uses standard PEP 681 `@dataclass_transform` |

### 8.2 Strict Typing Patterns for Java Developers

```python
from typing import Final, Protocol, TypedDict, TypeVar

T = TypeVar("T")
MAX_RETRIES: Final[int] = 3  # Like Java `final int`


# 1. Structural Typing (Duck Typing with static safety — like Go interfaces!)
class Serializable(Protocol):
    def to_json(self) -> str: ...


def persist(item: Serializable) -> int:
    payload = item.to_json()
    return len(payload)


# 2. TypedDict (Typed JSON/dict shapes without runtime class overhead)
class UserPayload(TypedDict):
    user_id: int
    email: str
    is_active: bool


def format_user(data: UserPayload) -> str:
    return f"{data['user_id']}:{data['email']}"


# 3. Type Narrowing (mypy/pyright narrows `str | None` -> `str`)
def normalize_code(code: str | None) -> str:
    if code is None:
        return "UNKNOWN"
    return code.strip().upper()  # Safe: narrowed to `str`
```

---

## 9. Internals: Wheels (`.whl`), Source Distributions (`.tar.gz`), `sys.path` & `pyvenv.cfg`

### 9.1 `sdist` vs. `wheel`

* **Source Distribution (`sdist`, `.tar.gz`):** Raw source code + `pyproject.toml`. Installing an `sdist` requires running the build backend (`hatchling`, `setuptools`) and possibly compiling C/Rust extensions (`gcc`, `rustc`).
* **Wheel (`.whl`, ZIP archive):** Pre-built binary distribution (like a `.jar`). Installing a wheel is just unzipping files into `site-packages/` and generating console scripts—zero build step.
  * **Wheel Naming Convention (PEP 427):** `{distribution}-{version}(-{build})?-{python}-{abi}-{platform}.whl`
  * Example: `numpy-2.1.3-cp312-cp312-win_amd64.whl` (CPython 3.12, Windows 64-bit) vs. `fastapi-0.115.0-py3-none-any.whl` (pure Python, any OS).

### 9.2 How `.venv` Isolation Works (`pyvenv.cfg` & `sys.path`)

When you run `.venv/bin/python`, CPython looks one directory up for `pyvenv.cfg`:

```ini
home = C:\Users\dev\.local\share\uv\python\cpython-3.12.7-windows-x86_64-none
implementation = CPython
uv = 0.5.1
version_info = 3.12.7
include-system-site-packages = false
```

Because `include-system-site-packages = false`, CPython skips the global `site-packages` and sets `sys.prefix` to `.venv`, ensuring 100% dependency isolation.

---

## 10. Production Multi-Stage `uv` Dockerfiles

In Java, you build a fat JAR in a `maven:3.9-eclipse-temurin-21` builder stage and copy only the JAR into a slim `eclipse-temurin:21-jre-alpine` runtime stage.

With **`uv`**, we do the exact same multi-stage pattern:
1. **Builder Stage:** Uses `ghcr.io/astral-sh/uv:python3.12-bookworm-slim`, installs dependencies with `--mount=type=cache`, `--frozen`, `--no-dev`, and `--compile-bytecode` (pre-compiles `.pyc` files for faster container cold-start).
2. **Runtime Stage:** Uses clean `python:3.12-slim-bookworm` (no `uv`, no `gcc`, no build caches), copies only `/app/.venv` and `/app/src`, and runs as a **non-root user**.

```dockerfile
# ============================================================================
# Stage 1: Builder (Installs dependencies & compiles bytecode into /app/.venv)
# ============================================================================
FROM ghcr.io/astral-sh/uv:0.5.1-python3.12-bookworm-slim AS builder

ENV UV_COMPILE_BYTECODE=1 \
    UV_LINK_MODE=copy \
    UV_PYTHON_DOWNLOADS=never

WORKDIR /app

# 1. Install dependencies FIRST (cached layer unless pyproject.toml or uv.lock changes)
RUN --mount=type=cache,target=/root/.cache/uv \
    --mount=type=bind,source=uv.lock,target=uv.lock \
    --mount=type=bind,source=pyproject.toml,target=pyproject.toml \
    uv sync --frozen --no-install-project --no-dev

# 2. Copy source code and install the project itself
COPY pyproject.toml uv.lock README.md ./
COPY src ./src
RUN --mount=type=cache,target=/root/.cache/uv \
    uv sync --frozen --no-dev --no-editable

# ============================================================================
# Stage 2: Minimal Runtime (No uv, no build tools, non-root user)
# ============================================================================
FROM python:3.12-slim-bookworm AS runtime

# Create unprivileged user for container security
RUN groupadd --gid 10001 appgroup \
    && useradd --uid 10001 --gid appgroup --shell /sbin/nologin --create-home appuser

WORKDIR /app

# Copy pre-built virtual environment from builder
COPY --from=builder --chown=appuser:appgroup /app/.venv /app/.venv
COPY --from=builder --chown=appuser:appgroup /app/src /app/src

# Put .venv/bin on PATH so `uvicorn` / `python` resolve directly
ENV PATH="/app/.venv/bin:$PATH" \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

USER appuser

EXPOSE 8000

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health')" || exit 1

CMD ["uvicorn", "order_analytics.main:app", "--host", "0.0.0.0", "--port", "8000"]
```

**Essential `.dockerignore`:**

```text
.venv/
__pycache__/
*.pyc
.pytest_cache/
.mypy_cache/
.ruff_cache/
.git/
dist/
build/
*.egg-info/
tests/
```

---

## 11. Performance Benchmarks (`pip` vs `uv`, `flake8+black+isort` vs `ruff`)

| Benchmark Task (Medium FastAPI + Pydantic + SQLAlchemy + Pytest Project) | Legacy Python Tools | Modern Rust Tools | Speedup |
| :--- | :--- | :--- | :--- |
| **Cold Dependency Resolve + Install** | `pip install` (~28.4s) / `poetry` (~34.0s) | `uv sync` (~1.2s) | **~24x faster** |
| **Warm Cache Re-install** | `pip install` (~6.8s) | `uv sync` (~0.18s) | **~37x faster** |
| **Lint + Import Sort (100k LOC)** | `flake8` + `isort` (~8.5s) | `ruff check` (~0.06s) | **~140x faster** |
| **Code Formatting (100k LOC)** | `black` (~4.2s) | `ruff format` (~0.04s) | **~105x faster** |

---

## 12. Final Real-Time Production Project: Complete Microservice Packaging, CI & Docker Blueprint

Below is a complete, copy-paste-ready production blueprint combining **`pyproject.toml`**, **`src/` layout**, **`Ruff`**, **`mypy --strict`**, **GitHub Actions CI**, and **build automation** for a real microservice (`telemetry-ingestor`).

### 12.1 Project Layout

```text
telemetry-ingestor/
├── .github/workflows/ci.yml
├── .dockerignore
├── Dockerfile
├── Makefile
├── pyproject.toml
├── uv.lock
├── src/
│   └── telemetry_ingestor/
│       ├── __init__.py
│       ├── py.typed
│       ├── config.py
│       └── main.py
└── tests/
    └── test_main.py
```

### 12.2 Application Code (`src/telemetry_ingestor/config.py` & `main.py`)

```python
# src/telemetry_ingestor/config.py
from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Typed environment configuration (equivalent to Spring @ConfigurationProperties)."""

    model_config = SettingsConfigDict(env_prefix="TELEMETRY_", env_file=".env")

    service_name: str = "telemetry-ingestor"
    log_level: str = Field(default="INFO", pattern="^(DEBUG|INFO|WARNING|ERROR)$")
    batch_limit: int = Field(default=500, ge=1, le=10_000)


settings = Settings()
```

```python
# src/telemetry_ingestor/main.py
from fastapi import FastAPI
from pydantic import BaseModel, Field

from telemetry_ingestor.config import settings

app = FastAPI(title=settings.service_name, version="1.0.0")


class MetricEvent(BaseModel):
    service: str = Field(min_length=1, max_length=64)
    latency_ms: float = Field(ge=0.0)
    status_code: int = Field(ge=100, le=599)


class IngestResponse(BaseModel):
    accepted: int
    service: str


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": settings.service_name}


@app.post("/v1/metrics", response_model=IngestResponse)
def ingest_metrics(events: list[MetricEvent]) -> IngestResponse:
    accepted = min(len(events), settings.batch_limit)
    return IngestResponse(accepted=accepted, service=settings.service_name)
```

### 12.3 `Makefile` & GitHub Actions CI (`.github/workflows/ci.yml`)

```makefile
.PHONY: setup lint format typecheck test build docker

setup:
	uv sync

lint:
	uv run ruff check .
	uv run ruff format --check .

format:
	uv run ruff check --fix .
	uv run ruff format .

typecheck:
	uv run mypy src

test:
	uv run pytest --cov=src/telemetry_ingestor --cov-report=term-missing

build:
	uv build

docker:
	docker build -t telemetry-ingestor:latest .
```

```yaml
# .github/workflows/ci.yml
name: Python CI

on:
  push:
    branches: [main]
  pull_request:

jobs:
  quality-and-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Install uv
        uses: astral-sh/setup-uv@v4
        with:
          enable-cache: true

      - name: Set up Python & install dependencies
        run: uv sync --frozen

      - name: Lint & Format Check (Ruff)
        run: |
          uv run ruff check .
          uv run ruff format --check .

      - name: Strict Type Check (mypy)
        run: uv run mypy src

      - name: Run Unit Tests (pytest)
        run: uv run pytest --cov=src --cov-fail-under=85
```


---

## 13. `uv` Workspaces & Monorepo Architecture (Maven Multi-Module Equivalent)

In Java, large enterprise platforms use a **Maven Multi-Module** (`<modules>`) or **Gradle Composite Build** (`include(":core", ":api", ":worker")`) to share internal libraries across microservices without publishing to an artifact repository on every commit.

`uv` supports the exact same pattern natively via **`[tool.uv.workspace]`**, resolving all workspace members into a **single shared `uv.lock` and `.venv`**.

### 13.1 Monorepo Directory Structure

```text
enterprise-platform/
├── pyproject.toml              # Root workspace manifest
├── uv.lock                     # Single deterministic lockfile for ALL services
├── libs/
│   └── platform-core/          # Shared internal library (like :common-lib)
│       ├── pyproject.toml
│       └── src/platform_core/
│           ├── __init__.py
│           ├── py.typed
│           └── logging.py
└── services/
    ├── billing-api/            # FastAPI service depending on platform-core
    │   ├── pyproject.toml
    │   └── src/billing_api/
    │       ├── __init__.py
    │       └── main.py
    └── ml-worker/              # Background worker depending on platform-core
        ├── pyproject.toml
        └── src/ml_worker/
            ├── __init__.py
            └── tasks.py
```

### 13.2 Workspace `pyproject.toml` Files

```toml
# Root: enterprise-platform/pyproject.toml
[tool.uv.workspace]
members = ["libs/*", "services/*"]

[dependency-groups]
dev = [
    "pytest>=8.3.0",
    "ruff>=0.7.0",
    "mypy>=1.13.0",
]
```

```toml
# Shared Library: libs/platform-core/pyproject.toml
[build-system]
requires = ["hatchling>=1.25.0"]
build-backend = "hatchling.build"

[project]
name = "platform-core"
version = "0.1.0"
requires-python = ">=3.12"
dependencies = ["structlog>=24.4.0"]

[tool.hatch.build.targets.wheel]
packages = ["src/platform_core"]
```

```toml
# Service: services/billing-api/pyproject.toml
[build-system]
requires = ["hatchling>=1.25.0"]
build-backend = "hatchling.build"

[project]
name = "billing-api"
version = "0.1.0"
requires-python = ">=3.12"
dependencies = [
    "fastapi>=0.115.0",
    "platform-core",   # Resolved from local workspace!
]

[tool.uv.sources]
platform-core = { workspace = true }

[tool.hatch.build.targets.wheel]
packages = ["src/billing_api"]
```

**Workspace CLI Commands:**

```bash
# Sync entire monorepo into root .venv
uv sync --all-packages

# Run tests for a specific service only
uv run --package billing-api pytest

# Build a wheel for billing-api
uv build --package billing-api
```

---

## 14. Poetry & Hatch Configurations + Migrating to `uv`

Even if you standardize on `uv` for new projects, you will encounter **Poetry** and **Hatch** in existing Python repositories.

### 14.1 Poetry 2.0 Configuration Example

```toml
[tool.poetry]
name = "legacy-orders"
version = "1.2.0"
description = "Order processing service"
authors = ["Team <team@example.com>"]
packages = [{ include = "legacy_orders", from = "src" }]

[tool.poetry.dependencies]
python = "^3.12"
fastapi = "^0.115.0"
sqlalchemy = "^2.0.35"

[tool.poetry.group.dev.dependencies]
pytest = "^8.3.0"
ruff = "^0.7.0"

[build-system]
requires = ["poetry-core>=1.9.0"]
build-backend = "poetry.core.masonry.api"
```

### 14.2 Hatch Configuration with Dynamic Git Versioning (`hatch-vcs`)

Hatch shines for **open-source libraries** that need automatic version derivation from Git tags (like Gradle `nebula-release` or `axion-release-plugin`) and multi-version test matrices:

```toml
[build-system]
requires = ["hatchling>=1.25.0", "hatch-vcs>=0.4.0"]
build-backend = "hatchling.build"

[project]
name = "my-oss-sdk"
dynamic = ["version"]  # Derived from Git tag e.g. v1.4.2
requires-python = ">=3.10"
dependencies = ["httpx>=0.27.0"]

[tool.hatch.version]
source = "vcs"

[tool.hatch.build.hooks.vcs]
version-file = "src/my_oss_sdk/_version.py"

# Test matrix across Python 3.10, 3.11, 3.12, 3.13
[tool.hatch.envs.test]
dependencies = ["pytest>=8.3.0", "pytest-cov>=6.0.0"]

[[tool.hatch.envs.test.matrix]]
python = ["3.10", "3.11", "3.12", "3.13"]

[tool.hatch.envs.test.scripts]
run = "pytest --cov=src/my_oss_sdk {args}"
```

---

## 15. Private PyPI Registries, PEP 668 & Supply Chain Security

### 15.1 PEP 668 (`externally-managed-environment`)

On modern Linux distros (Ubuntu 24.04+, Debian 12+, Fedora), running `pip install requests` globally fails with:

```text
error: externally-managed-environment
× This environment is externally managed
```

**Why:** System tools (`apt`, `dnf`) depend on system Python packages. Modifying global `site-packages` with `pip` breaks OS package managers. **Always** use `uv sync`, `python -m venv .venv`, or `uvx <cli-tool>`.

### 15.2 Private Artifact Registries (Artifactory / Nexus / AWS CodeArtifact)

In Java, you configure `<repositories>` in `settings.xml` or `build.gradle.kts`. In `uv`, configure custom indexes in `pyproject.toml` or `~/.config/uv/uv.toml`:

```toml
# pyproject.toml: Add private corporate PyPI index
[[tool.uv.index]]
name = "corp-pypi"
url = "https://artifactory.corp.internal/artifactory/api/pypi/pypi-local/simple"
explicit = true  # Only fetch packages explicitly pinned to this index

[tool.uv.sources]
internal-auth-sdk = { index = "corp-pypi" }
```

### 15.3 Supply Chain Security (`pip-audit`, Ruff `S` Rules, Lockfile Verification)

```bash
# 1. Verify uv.lock matches pyproject.toml without network access (CI gate)
uv lock --check

# 2. Scan installed dependencies for known CVEs (like OWASP Dependency-Check)
uvx pip-audit

# 3. Export pinned requirements with SHA-256 hashes for air-gapped environments
uv export --frozen --no-dev --format requirements-txt > requirements.lock.txt
```

---

## 16. Pre-Commit Hooks & `pyright` Strict Configuration

### 16.1 `.pre-commit-config.yaml`

Run Ruff and Mypy automatically before every `git commit`:

```yaml
repos:
  - repo: https://github.com/pre-commit/pre-commit-hooks
    rev: v5.0.0
    hooks:
      - id: trailing-whitespace
      - id: end-of-file-fixer
      - id: check-yaml
      - id: check-toml
      - id: check-added-large-files
        args: ["--maxkb=500"]

  - repo: https://github.com/astral-sh/ruff-pre-commit
    rev: v0.7.3
    hooks:
      - id: ruff
        args: ["--fix"]
      - id: ruff-format

  - repo: https://github.com/pre-commit/mirrors-mypy
    rev: v1.13.0
    hooks:
      - id: mypy
        additional_dependencies: ["pydantic>=2.9.0", "fastapi>=0.115.0"]
```

### 16.2 `pyright` / `basedpyright` Configuration (`pyproject.toml`)

```toml
[tool.pyright]
include = ["src", "tests"]
pythonVersion = "3.12"
typeCheckingMode = "strict"
reportMissingTypeStubs = false
reportUnknownMemberType = true
reportUnusedImport = true
reportUnusedVariable = true
```

---

## 17. Editable Installs Internals (PEP 660) & Runtime Inspection

When you run `uv sync` (or `pip install -e .`), how does Python import `src/order_analytics` when it's not physically copied into `.venv/lib/python3.12/site-packages/`?

### 17.1 Inspecting `sys.path`, `.pth` Files, and `importlib.metadata`

* **PEP 660** generates an `__editable__.<pkg>-<ver>.pth` file and an `__editable___<pkg>_finder.py` meta-path finder inside `site-packages/`.
* You can inspect package versions, entrypoints, and import origins at runtime (useful for `/health` or `/version` endpoints):

```python
from __future__ import annotations

import importlib.metadata
import sys
from pathlib import Path


def inspect_runtime_environment(package_name: str) -> dict[str, object]:
    """
    Inspect where Python resolves packages and read installed wheel metadata.
    Java equivalent: reading META-INF/MANIFEST.MF + ClassLoader.getResource().
    """
    try:
        dist = importlib.metadata.distribution(package_name)
        version = dist.version
        # Check PEP 610 direct_url.json to see if installed in editable mode
        direct_url = dist.read_text("direct_url.json")
    except importlib.metadata.PackageNotFoundError:
        version = "not-installed"
        direct_url = None

    return {
        "python_executable": sys.executable,
        "venv_prefix": sys.prefix,
        "base_prefix": sys.base_prefix,
        "is_venv": sys.prefix != sys.base_prefix,
        "package_version": version,
        "direct_url": direct_url,
        "site_packages_paths": [str(Path(p)) for p in sys.path if "site-packages" in p],
    }
```

---

## 18. Docker Compose for Local Dev & Production Worker Tuning

### 18.1 `compose.yaml` (FastAPI + Postgres + Redis + Live Reload)

```yaml
services:
  api:
    build:
      context: .
      dockerfile: Dockerfile
    ports:
      - "8000:8000"
    environment:
      TELEMETRY_LOG_LEVEL: DEBUG
      DATABASE_URL: postgresql+asyncpg://app:secret@postgres:5432/telemetry
      REDIS_URL: redis://redis:6379/0
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy

  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: app
      POSTGRES_PASSWORD: secret
      POSTGRES_DB: telemetry
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U app -d telemetry"]
      interval: 5s
      timeout: 3s
      retries: 5

  redis:
    image: redis:7-alpine
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s
      timeout: 3s
      retries: 5
```

### 18.2 Production ASGI Worker Tuning (Uvicorn / Gunicorn)

In Java/Spring Boot, Tomcat uses a multi-threaded pool (`server.tomcat.threads.max=200`) inside a single JVM process. In Python, because of the **GIL** (Global Interpreter Lock), a single `uvicorn` process only uses **1 CPU core** for Python bytecode.

To saturate multi-core containers or VMs:
* **In Kubernetes (recommended):** Run **1 worker per Pod** (`uvicorn app.main:app --workers 1`) and scale horizontally via Kubernetes `replicas` + HPA (CPU/memory limits = 1 vCPU per pod).
* **On bare-metal / VM:** Run multiple worker processes via `uvicorn --workers 4` (typically `2 * vCPUs + 1` for I/O-bound workloads, or `vCPUs` for CPU-bound ML inference) or `gunicorn -k uvicorn.workers.UvicornWorker -w 4`.
* **Graceful Shutdown:** Set `--timeout-graceful-shutdown 30` so in-flight HTTP requests finish before Kubernetes `SIGKILL`.


---

## 19. Native Extensions (`maturin` / `scikit-build-core`) & Wheel Inspection

Java uses JNI (`System.loadLibrary`) when calling C/C++ native libraries. Python packages like `polars`, `ruff`, `pydantic-core`, and `numpy` compile **Rust** or **C/C++** directly into Python `.whl` files as shared libraries (`.so` on Linux, `.pyd` on Windows, `.dylib` on macOS).

* **`maturin`:** The standard build backend for Rust + PyO3 Python extensions (`uv init --lib --build-backend maturin`).
* **`scikit-build-core`:** CMake-based build backend for C/C++ & CUDA extensions (used by OpenCV, PyTorch C++ extensions).

### 19.1 Programmatic Wheel Inspector (Verify Your Build Artifact)

Before pushing a `.whl` to PyPI or Artifactory, you can inspect its contents (since a `.whl` is a standard ZIP archive) to verify `py.typed`, no stray `tests/`, and valid `METADATA`:

```python
from __future__ import annotations

import zipfile
from pathlib import Path


def audit_wheel(wheel_path: Path) -> dict[str, object]:
    """
    Inspect a built .whl file for packaging best practices.
    Equivalent to running `jar tf target/app.jar` in Java.
    """
    if not wheel_path.exists() or wheel_path.suffix != ".whl":
        raise FileNotFoundError(f"Invalid wheel path: {wheel_path}")

    with zipfile.ZipFile(wheel_path, "r") as zf:
        names = zf.namelist()
        has_py_typed = any(name.endswith("py.typed") for name in names)
        has_tests = any(name.startswith("tests/") or "/tests/" in name for name in names)
        metadata_files = [n for n in names if n.endswith("METADATA")]
        metadata_preview = (
            zf.read(metadata_files[0]).decode("utf-8").splitlines()[:12]
            if metadata_files
            else []
        )

    return {
        "wheel": wheel_path.name,
        "total_files": len(names),
        "has_py_typed": has_py_typed,
        "accidentally_bundled_tests": has_tests,
        "metadata_header": metadata_preview,
    }
```

---

## 20. Troubleshooting Runbook: Top 10 Packaging, Ruff, `mypy` & Docker Errors

| Symptom / Error | Root Cause | Exact Fix |
| :--- | :--- | :--- |
| `ModuleNotFoundError: No module named 'my_pkg'` in `pytest` | Running `pytest` outside `.venv` or missing editable install in `src/` layout | Run `uv run pytest` (never bare `pytest`), and ensure `[tool.hatch.build.targets.wheel] packages = ["src/my_pkg"]`. |
| `error: externally-managed-environment` | PEP 668 protects OS Python from `pip install` | Use `uv sync` / `uv add` or `uvx <tool>` instead of global `pip`. |
| `uv sync --frozen` fails in CI | Developer edited `pyproject.toml` without updating `uv.lock` | Run `uv lock` locally and commit `uv.lock`. |
| `mypy` reports `Library stubs not installed for "requests"` | Third-party library lacks `py.typed` | Run `uv add --dev types-requests` or set `ignore_missing_imports = true` per module. |
| `mypy` ignores functions without type annotations | `mypy` skips untyped functions by default | Enable `strict = true` (sets `disallow_untyped_defs = true`). |
| Ruff `B006` on `def f(x=[])` | Mutable default argument shared across all calls | Use `x: list[str] | None = None` and initialize inside the function. |
| Ruff `S101` in `tests/` | Bandit rule flags `assert` in production code | Add `"tests/**/*.py" = ["S101"]` under `[tool.ruff.lint.per-file-ignores]`. |
| Docker image is >1.2 GB | Copied `uv` cache, `gcc`, or didn't use multi-stage build | Use multi-stage `Dockerfile` copying only `/app/.venv` into `python:3.12-slim-bookworm`. |
| Container cold start is slow | Python compiling `.py` to `.pyc` at startup | Set `ENV UV_COMPILE_BYTECODE=1` in builder stage. |
| `Ctrl+C` / `SIGTERM` hangs in Docker | Shell form `CMD uvicorn ...` spawns `/bin/sh -c` PID 1 | Use exec-form JSON array: `CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0"]`. |

---

## 21. Quick-Reference Command Cheat Sheet

| Task | Command |
| :--- | :--- |
| Create new `src/` package | `uv init --package my-service` |
| Install Python 3.12 | `uv python install 3.12 && uv python pin 3.12` |
| Add runtime dependency | `uv add fastapi pydantic` |
| Add dev-only dependency | `uv add --dev pytest ruff mypy` |
| Sync exact lockfile (CI/prod) | `uv sync --frozen --no-dev` |
| Run one-off CLI tool | `uvx ruff check .` |
| Lint + auto-fix + format | `uv run ruff check --fix . && uv run ruff format .` |
| Strict type check | `uv run mypy src` |
| Build `.whl` & `.tar.gz` | `uv build` |
| Audit wheel contents | `python -c "from pathlib import Path; ..."` |


---

## 22. PEP Standards & Wheel Binary Format Internals (`517`, `518`, `621`, `660`, `735`)

Modern Python packaging is governed by interoperable PEPs that decouple **frontends** (`uv`, `pip`, `build`) from **build backends** (`hatchling`, `setuptools`, `flit-core`, `maturin`).

| PEP | Title / Scope | What It Standardized | Key Takeaway |
| :--- | :--- | :--- | :--- |
| **PEP 518** | `[build-system]` in `pyproject.toml` | `requires` + `build-backend` bootstrap table | Eliminates `setup.py` chicken-and-egg dependency failures |
| **PEP 517** | Build System Interface | `build_wheel()`, `build_sdist()`, `prepare_metadata_for_build_wheel()` | Frontends invoke backends in an isolated venv |
| **PEP 621** | `[project]` Metadata Table | `name`, `version`, `dependencies`, `[project.scripts]` | Single portable metadata format across all backends |
| **PEP 660** | Editable Installs for PEP 517 | `build_editable()` hook using `.pth` / import hooks | `uv sync` / `pip install -e .` without `setup.py develop` |
| **PEP 735** | `[dependency-groups]` | Non-packaged dev/test/lint dependency groups | Replaces ad-hoc `[project.optional-dependencies].dev` hacks |
| **PEP 427** | The Wheel Binary Package Format | `.whl` ZIP archive layout + `{dist}-{ver}.dist-info/` | Zero code execution at install time—just unzip & verify |

### 22.1 Inside a `.whl` Archive: `WHEEL`, `METADATA`, `RECORD`, `entry_points.txt`

A wheel is a standard ZIP file named `{distribution}-{version}(-{build})?-{python}-{abi}-{platform}.whl` (e.g., `my_service-0.4.2-py3-none-any.whl` for pure Python, or `orjson-3.10.7-cp312-cp312-manylinux_2_17_x86_64.whl` for C/Rust extensions).

Inside `{dist}-{ver}.dist-info/`:
1. **`WHEEL`**: Declares wheel spec version (`Wheel-Version: 1.0`), `Generator: hatchling 1.25.0`, `Root-Is-Purelib: true|false`, and supported `Tag: py3-none-any`.
2. **`METADATA`**: RFC 822 headers (`Metadata-Version: 2.3`, `Name`, `Version`, `Requires-Python`, `Requires-Dist`) followed by the `README.md` body.
3. **`RECORD`**: CSV manifest of **every file** in the wheel (`relative/path,sha256=<urlsafe-b64>,<byte_size>`). Installers verify every SHA-256 hash on unpack and use `RECORD` for clean uninstalls.
4. **`entry_points.txt`**: Maps `[console_scripts]` (e.g., `my-cli = my_pkg.cli:main`) so `uv`/`pip` generates OS-native wrapper binaries in `.venv/bin/` (or `.venv/Scripts/` on Windows).

### 22.2 Programmatic Wheel Verifier & SHA-256 `RECORD` Auditor

```python
from __future__ import annotations

import base64
import csv
import hashlib
import io
import zipfile
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class WheelAuditReport:
    wheel_name: str
    total_entries: int
    verified_hashes: int
    mismatched_files: list[str]
    missing_from_record: list[str]
    wheel_tags: list[str]
    console_scripts: dict[str, str]


def verify_wheel_integrity(wheel_path: Path) -> WheelAuditReport:
    """
    Independently verify every SHA-256 digest in a .whl's RECORD file,
    parse WHEEL tags, and extract console_scripts entry points.
    """
    if not wheel_path.exists() or wheel_path.suffix != ".whl":
        raise FileNotFoundError(f"Expected .whl file, got: {wheel_path}")

    with zipfile.ZipFile(wheel_path, "r") as zf:
        names = set(zf.namelist())
        dist_info_dirs = {n.split("/")[0] for n in names if ".dist-info/" in n}
        if len(dist_info_dirs) != 1:
            raise ValueError(f"Expected exactly 1 .dist-info dir, found: {dist_info_dirs}")
        dist_info = next(iter(dist_info_dirs))

        # 1. Parse WHEEL tags
        wheel_meta = zf.read(f"{dist_info}/WHEEL").decode("utf-8")
        tags = [
            line.split(":", 1)[1].strip()
            for line in wheel_meta.splitlines()
            if line.startswith("Tag:")
        ]

        # 2. Parse entry_points.txt if present
        scripts: dict[str, str] = {}
        ep_path = f"{dist_info}/entry_points.txt"
        if ep_path in names:
            in_scripts = False
            for raw in zf.read(ep_path).decode("utf-8").splitlines():
                line = raw.strip()
                if line.startswith("[") and line.endswith("]"):
                    in_scripts = line == "[console_scripts]"
                elif in_scripts and "=" in line:
                    cmd, target = (part.strip() for part in line.split("=", 1))
                    scripts[cmd] = target

        # 3. Verify every SHA-256 hash in RECORD
        record_path = f"{dist_info}/RECORD"
        record_text = zf.read(record_path).decode("utf-8")
        recorded_paths: set[str] = set()
        mismatched: list[str] = []
        verified = 0

        reader = csv.reader(io.StringIO(record_text))
        for row in reader:
            if not row:
                continue
            rel_path, digest_spec = row[0], row[1]
            recorded_paths.add(rel_path)
            if not digest_spec:
                # RECORD itself has an empty hash/size by PEP 427 spec
                continue
            algo, expected_b64 = digest_spec.split("=", 1)
            if algo != "sha256":
                mismatched.append(f"{rel_path} (unsupported algo: {algo})")
                continue
            actual_digest = hashlib.sha256(zf.read(rel_path)).digest()
            actual_b64 = base64.urlsafe_b64encode(actual_digest).rstrip(b"=").decode("ascii")
            if actual_b64 != expected_b64:
                mismatched.append(rel_path)
            else:
                verified += 1

        missing = sorted(names - recorded_paths)

    return WheelAuditReport(
        wheel_name=wheel_path.name,
        total_entries=len(names),
        verified_hashes=verified,
        mismatched_files=mismatched,
        missing_from_record=missing,
        wheel_tags=tags,
        console_scripts=scripts,
    )
```

---

## 23. `uv` Internals: PubGrub SAT Resolver, Global Cache & Hardlink Architecture

Why is `uv` 10–100× faster than `pip`? Not just because it is written in Rust—it replaces three architectural bottlenecks:

1. **PubGrub SAT Solver with Conflict-Driven Clause Learning (CDCL):**
   - `pip` uses `resolvelib` with backtracking; on deep diamond conflicts, it can re-download dozens of wheels just to read `METADATA`.
   - `uv` uses **PubGrub**, an incremental SAT solver that learns *incompatibility clauses* (e.g., `foo >=2.0` is incompatible with `bar <1.5`) and jumps directly past dead-end branches, producing human-readable conflict trees.
2. **HTTP Range Requests for Wheel `METADATA`:**
   - Instead of downloading a 200 MB wheel (e.g. `torch`) to inspect its dependencies, `uv` issues an HTTP `Range` request for the ZIP central directory at the end of the `.whl` file and fetches **only** `.dist-info/METADATA`.
3. **Content-Addressed Global Cache + Copy-on-Write / Hardlinks:**
   - Downloaded wheels are unpacked **once** into `~/.cache/uv/archive-v0/` (or `%LOCALAPPDATA%\uv\cache`).
   - Creating a `.venv` does **not** copy megabytes of files: on Linux/Windows NTFS it creates **hardlinks** (or APFS `clonefile` CoW clones on macOS) from the global cache into `.venv/lib/python3.12/site-packages/`. Creating a fresh 500 MB ML `.venv` takes **< 50 ms** and **0 extra disk bytes**.

### 23.1 `uv.lock` & Reproducible Environments

- `uv.lock` is a **cross-platform** universal lockfile (TOML): a single `uv lock` on macOS records hashes and markers for Linux (`manylinux`), Windows (`win_amd64`), and macOS (`arm64`) simultaneously.
- In CI/Docker, always run `uv sync --frozen --no-dev` so `uv` fails immediately if `pyproject.toml` drifted from `uv.lock`.

---

## 24. Ruff Rust AST & Rule Categories (`E`, `F`, `I`, `B`, `UP`, `SIM`, `ASYNC`, `S`)

Ruff parses Python into a lossless Rust AST (`ruff_python_parser`) and runs **800+ rules** in a single parallel pass—replacing `flake8`, `isort`, `pyupgrade`, `bandit`, `flake8-bugbear`, and `black` in ~15 ms.

| Prefix | Origin / Plugin | What It Catches | High-Signal Example |
| :--- | :--- | :--- | :--- |
| **`E` / `W`** | `pycodestyle` | Whitespace, indentation, line-length (`E501`) | Trailing whitespace, ambiguous `l`/`O` names |
| **`F`** | `pyflakes` | Logic errors, unused imports/vars, undefined names | `F401` unused import, `F821` undefined name, `F841` unused local |
| **`I`** | `isort` | Import sorting & grouping (stdlib $\to$ third-party $\to$ local) | Deterministic import order with `--fix` |
| **`B`** | `flake8-bugbear` | Subtle Python footguns & design bugs | `B006` mutable default arg, `B023` loop-variable late binding |
| **`UP`** | `pyupgrade` | Legacy Python syntax when `target-version = "py312"` | `List[int]` $\to$ `list[int]`, `Optional[X]` $\to$ `X \| None` |
| **`SIM`** | `flake8-simplify` | Overly nested/verbose control flow | `SIM102` collapsible `if`, `SIM115` context manager for `open()` |
| **`ASYNC`** | `flake8-async` | Blocking I/O inside `async def` functions | `ASYNC101`/`ASYNC230` calling `time.sleep` or `open()` in `async def` |
| **`S`** | `flake8-bandit` | Security vulnerabilities | `S105` hardcoded password, `S602` `subprocess(..., shell=True)`, `S311` non-crypto `random` |
| **`RUF`** | Ruff-native | Ruff-specific correctness & perf rules | `RUF006` dangling `asyncio.create_task()` without storing reference! |

### 24.1 Production `pyproject.toml` Ruff Configuration

```toml
[tool.ruff]
target-version = "py312"
line-length = 100
src = ["src", "tests"]

[tool.ruff.lint]
select = [
    "E", "W", "F", "I", "B", "UP", "SIM", "ASYNC", "S", "RUF",
]
ignore = [
    "E501", # Handled by `ruff format`
]

[tool.ruff.lint.per-file-ignores]
"tests/**/*.py" = [
    "S101", # Allow `assert` in pytest
    "S105", # Allow test fixture dummy tokens
    "S106",
]

[tool.ruff.lint.isort]
known-first-party = ["my_service"]
```

---

## 25. `mypy --strict` vs `pyright`: Type Narrowing, Generics, Variance & Protocols

| Feature / Behavior | `mypy --strict` | `pyright` / `basedpyright` |
| :--- | :--- | :--- |
| **Implementation Language** | Python (compiled with `mypyc` C extensions) | TypeScript / Node.js (powers Pylance in VS Code) |
| **Default Unannotated Functions** | Skipped unless `disallow_untyped_defs = true` (`--strict`) | Checks bodies & infers return types by default |
| **Type Narrowing** | `isinstance`, `is None`, `TypeGuard`, `TypeIs` (3.13/typing_extensions) | Deeper control-flow narrowing (e.g. dict key checks, tuple length) |
| **Generics & Variance** | PEP 484 `TypeVar(..., covariant=True)` + PEP 695 `[T]` | Full PEP 695 auto-variance inference |
| **Plugin Ecosystem** | Mature (`pydantic.mypy`, `sqlalchemy.ext.mypy`) | Uses standard `dataclass_transform` (PEP 681); no custom plugins |

### 25.1 Type Narrowing, PEP 695 Generics, Variance & `Protocol` in Practice

```python
from __future__ import annotations

from collections.abc import Sequence
from typing import Protocol, TypeGuard, runtime_checkable


# 1. Structural subtyping (Duck Typing checked statically) via Protocol
@runtime_checkable
class Serializable(Protocol):
    def to_bytes(self) -> bytes: ...


# 2. PEP 695 Generic Class (Python 3.12+) — clean syntax, no manual TypeVar boilerplate
class Result[T, E: Exception]:
    """Rust-inspired Result[T, E] container with static type safety."""

    def __init__(self, value: T | None = None, error: E | None = None) -> None:
        self._value = value
        self._error = error

    def is_ok(self) -> bool:
        return self._error is None

    def unwrap(self) -> T:
        if self._error is not None:
            raise self._error
        assert self._value is not None
        return self._value


# 3. TypeGuard for custom type narrowing across module boundaries
def is_non_empty_str_list(val: Sequence[object]) -> TypeGuard[list[str]]:
    return isinstance(val, list) and all(isinstance(item, str) for item in val)


def process_payload(items: Sequence[object]) -> str:
    if is_non_empty_str_list(items):
        # Type checker narrows `items` from Sequence[object] -> list[str]
        return ", ".join(s.upper() for s in items)
    return ""
```

> **Variance Rule of Thumb:**
> - **Read-only containers** (`Sequence[T]`, `Mapping[K, V]`) are **covariant** in `T`/`V`: `list[Dog]` is NOT a `list[Animal]` (invariant, because `.append(Cat())` would corrupt it), whereas `Sequence[Dog]` **is** a `Sequence[Animal]`.
> - **Write-only / consumer callbacks** (`Callable[[T], None]`) are **contravariant** in parameter `T`.

---

## 26. Multi-Stage Docker Builds: `--mount=type=cache`, Distroless & Slim Hardening

A production Python container must be:
1. **Small** (< 150 MB instead of 1.2 GB) by excluding `uv`, `gcc`, headers, and wheel caches from the final stage.
2. **Fast to rebuild** via BuildKit `--mount=type=cache` and layer ordering (`pyproject.toml` + `uv.lock` *before* `src/`).
3. **Hardened**: non-root UID/GID (`10001`), `PYTHONDONTWRITEBYTECODE=1`, `PYTHONUNBUFFERED=1`, `UV_COMPILE_BYTECODE=1`, and exec-form `ENTRYPOINT`/`CMD` so `SIGTERM` reaches `uvicorn`/`gunicorn` PID 1 cleanly.

```dockerfile
# syntax=docker/dockerfile:1.7

# ---- Stage 1: Builder (with uv + build tools) ----
FROM ghcr.io/astral-sh/uv:0.5-python3.12-bookworm-slim AS builder

ENV UV_COMPILE_BYTECODE=1 \
    UV_LINK_MODE=copy \
    UV_PYTHON_DOWNLOADS=never

WORKDIR /app

# 1. Install dependencies first (cached unless pyproject.toml or uv.lock changes)
RUN --mount=type=cache,target=/root/.cache/uv \
    --mount=type=bind,source=uv.lock,target=uv.lock \
    --mount=type=bind,source=pyproject.toml,target=pyproject.toml \
    uv sync --frozen --no-install-project --no-dev

# 2. Copy application source and install the project itself
COPY src/ ./src/
COPY pyproject.toml uv.lock README.md ./
RUN --mount=type=cache,target=/root/.cache/uv \
    uv sync --frozen --no-dev --no-editable


# ---- Stage 2: Hardened Runtime (minimal slim image, no uv/pip/gcc) ----
FROM python:3.12-slim-bookworm AS runtime

# Create dedicated non-root user (UID 10001)
RUN groupadd --gid 10001 appgroup \
    && useradd --uid 10001 --gid appgroup --shell /usr/sbin/nologin --create-home appuser

WORKDIR /app

# Copy ONLY the self-contained virtual environment from builder
COPY --from=builder --chown=appuser:appgroup /app/.venv /app/.venv

ENV PATH="/app/.venv/bin:$PATH" \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

USER 10001:10001
EXPOSE 8000

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD ["python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health', timeout=2)"]

# Exec form ensures PID 1 receives SIGTERM directly from Kubernetes/Docker
CMD ["uvicorn", "my_service.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "2"]
```

---

## 27. Production War Room: 5 Real-World Packaging, Typing & Docker RCAs

### RCA-1: Editable Install Leak in Production Docker Image (`ModuleNotFoundError`)
- **Symptom:** Container built cleanly in CI, then crashed on Kubernetes startup with `ModuleNotFoundError: No module named 'my_service'`.
- **Root Cause:** Stage 1 ran `uv sync --frozen --no-dev` (which defaults to an **editable** install pointing to `/app/src`), and Stage 2 copied only `/app/.venv` without `/app/src`.
- **Fix:** Pass `--no-editable` in Stage 1 (`uv sync --frozen --no-dev --no-editable`) so the package is installed directly into `.venv/lib/python3.12/site-packages/`.

### RCA-2: `UV_LINK_MODE=hardlink` Failure Across Docker OverlayFS Mounts
- **Symptom:** `uv sync` with `--mount=type=cache,target=/root/.cache/uv` threw `EXDEV: Invalid cross-device link` or fell back to slow file copies.
- **Root Cause:** BuildKit cache mounts live on a separate filesystem from `/app/.venv`, making POSIX `link()` across devices impossible.
- **Fix:** Explicitly set `ENV UV_LINK_MODE=copy` inside the Dockerfile builder stage.

### RCA-3: Dangling `asyncio.create_task()` Silently Garbage-Collected in Prod
- **Symptom:** Background webhook notifications randomly disappeared under load with zero exceptions logged.
- **Root Cause:** Fire-and-forget `asyncio.create_task(send_webhook())` without storing a reference. The event loop holds only a **weak reference** to tasks; CPython GC destroyed the task mid-flight.
- **Fix:** Enable Ruff rule **`RUF006`** (`asyncio-dangling-task`) in CI and store tasks in a `background_tasks: set[asyncio.Task[None]]` with `task.add_done_callback(background_tasks.discard)`.

### RCA-4: `mypy` Silent False-Pass on Untyped Module
- **Symptom:** A `TypeError: unsupported operand type(s) for +: 'int' and 'NoneType'` reached production despite `mypy src/` passing in CI.
- **Root Cause:** The new helper function lacked parameter/return annotations, and `pyproject.toml` did not set `strict = true` (`check_untyped_defs = false` by default in `mypy`).
- **Fix:** Enable `strict = true` under `[tool.mypy]` (or `disallow_untyped_defs = true` + `warn_return_any = true`).

### RCA-5: `SIGTERM` 30-Second Kill Timeout on Kubernetes Pod Rollout
- **Symptom:** Rolling deployments took 30+ seconds per pod and dropped in-flight HTTP requests with 502s.
- **Root Cause:** `Dockerfile` used shell-form `CMD uvicorn my_service.main:app ...`, which runs `/bin/sh -c` as PID 1. `/bin/sh` does not forward `SIGTERM` to `uvicorn`, so K8s waited `terminationGracePeriodSeconds` before sending `SIGKILL`.
- **Fix:** Switch to JSON exec-form `CMD ["uvicorn", ...]` and verify with `docker inspect --format='{{.Config.Cmd}}'`.


---

## 28. Build Backends Deep Dive: `hatchling` vs `setuptools` vs `maturin` & Dynamic Versioning

Choosing the right PEP 517 build backend in `[build-system]` determines build speed, monorepo flexibility, and native extension support.

| Build Backend | Language | Best For | Editable Install Mechanism (PEP 660) |
| :--- | :--- | :--- | :--- |
| **`hatchling`** | Pure Python | Modern pure-Python libraries & services (`uv init --package` default) | `.pth` + `editables` proxy hook |
| **`setuptools`** | Python | Legacy C/Cython extensions, complex `setup.py` hooks | `.pth` or strict import finder (`--config-settings editable_mode=strict`) |
| **`flit-core`** | Pure Python | Minimalist single-module packages with zero config | `.pth` file |
| **`maturin`** | Rust | Rust-backed Python extensions (`pyo3`, like `ruff`, `polars`, `pydantic-core`) | Compiles Rust `cdylib` into `.venv` |
| **`scikit-build-core`** | Python + CMake | C++/CUDA extensions (PyTorch custom ops, OpenCV) | CMake editable rebuilds |

### 28.1 Dynamic Git-Tag Versioning (`hatch-vcs`) & `py.typed` Enforcement

Hardcoding `version = "0.1.0"` in `pyproject.toml` leads to stale version bumps or CI tag mismatches. With `hatch-vcs`, the single source of truth is your Git tag (`v1.4.2`):

```toml
[build-system]
requires = ["hatchling>=1.25", "hatch-vcs>=0.4"]
build-backend = "hatchling.build"

[project]
name = "billing-sdk"
dynamic = ["version"]
requires-python = ">=3.12"
dependencies = ["httpx>=0.27", "pydantic>=2.9"]

[tool.hatch.version]
source = "vcs"

[tool.hatch.build.hooks.vcs]
# Auto-generates src/billing_sdk/_version.py at build time (add _version.py to .gitignore)
version-file = "src/billing_sdk/_version.py"

[tool.hatch.build.targets.wheel]
packages = ["src/billing_sdk"]

# Ensure PEP 561 `py.typed` marker and SQL/JSON assets are bundled inside the .whl
[tool.hatch.build.targets.wheel.force-include]
"src/billing_sdk/py.typed" = "billing_sdk/py.typed"
```

---

## 29. `uv` Workspaces (Monorepos) & Supply-Chain Security (`--extra-index-url` Defense)

### 29.1 Monorepo Workspaces in `uv`

Like Cargo workspaces in Rust or Maven multi-module builds in Java, a `uv` workspace lets multiple internal packages (`packages/core`, `services/api`, `services/worker`) share a **single root `uv.lock`** and a **single `.venv`**, with editable cross-package resolution:

```toml
# Root pyproject.toml
[project]
name = "acme-platform"
version = "0.1.0"
requires-python = ">=3.12"
dependencies = ["acme-core", "acme-api"]

[tool.uv.workspace]
members = ["packages/*", "services/*"]

[tool.uv.sources]
acme-core = { workspace = true }
acme-api = { workspace = true }
```

Running `uv sync` at the repo root installs `acme-core` and `acme-api` as editable workspace members, while pinning all third-party transitive dependencies in one unified `uv.lock`.

### 29.2 Dependency Confusion Defense: Private Registries

**The Vulnerability:** If you configure `pip install --extra-index-url https://internal.pypi.acme.dev/simple acme-auth`, `pip` queries **both** public PyPI and your internal index, and picks whichever has the **highest version number** (`99.0.0` uploaded by an attacker to public PyPI wins!).

**The `uv` Fix (Explicit Index Pinning):**
In `pyproject.toml`, bind internal packages explicitly to your private index so `uv` **never** looks up `acme-auth` on public PyPI:

```toml
[[tool.uv.index]]
name = "acme-internal"
url = "https://pkgs.acme.dev/simple/"
explicit = true  # Only used for packages mapped in [tool.uv.sources]

[tool.uv.sources]
acme-auth = { index = "acme-internal" }
```

Additionally, enforce **hash verification** in CI (`uv export --format requirements-txt --all-extras` includes `--hash=sha256:...` for every wheel and sdist) and generate a **CycloneDX SBOM** on every release:

```bash
# Generate SBOM for compliance & Trivy/Grype scanning
uvx cyclonedx-py environment .venv --of JSON -o sbom.cdx.json
trivy sbom sbom.cdx.json --severity HIGH,CRITICAL --exit-code 1
```

---

## 30. Distroless Containers vs Slim Images & Runtime Hardening

For ultra-minimal attack surface (zero shell `/bin/sh`, zero `apt`, zero `curl`), you can copy `/app/.venv` into `gcr.io/distroless/python3-debian12:nonroot`, **provided** the Python minor version in your builder (`python:3.12-slim-bookworm`) matches the distroless base image's Python ABI.

| Image Variant | Approx Size | Has Shell (`/bin/sh`)? | Debugging Experience | Best For |
| :--- | :--- | :--- | :--- | :--- |
| `python:3.12` (full Debian) | ~1.0 GB | Yes | Full (`gcc`, `git`, `curl`) | Never use in prod |
| `python:3.12-slim-bookworm` | ~140 MB | Yes | `kubectl exec` possible | General prod microservices |
| `gcr.io/distroless/python3-debian12:nonroot` | ~65 MB | **No** | Ephemeral debug containers (`kubectl debug`) | Regulated / FinTech / PCI-DSS |

### 30.1 Python Container Runtime Hardening Checklist

1. **Read-Only Root Filesystem:** In Kubernetes `securityContext`, set `readOnlyRootFilesystem: true` and mount an `emptyDir` at `/tmp` (for `tempfile` / Prometheus multiprocess dir).
2. **Drop All Linux Capabilities:** `capabilities: { drop: ["ALL"] }`.
3. **Disable Core Dumps & `PYTHONPYCACHEPREFIX`:** Since `UV_COMPILE_BYTECODE=1` pre-compiles `.pyc` files at build time, Python never needs write access to `site-packages` at runtime.
4. **Prevent `sys.path` Hijacking:** Pass `-P` (`PYTHONSAFEPATH=1` in Python 3.11+) so the current working directory is never implicitly prepended to `sys.path`.

---

## 31. Complete Production-Grade `pyproject.toml`, `justfile` & Pre-Commit Template

Below is a battle-tested `pyproject.toml` and `justfile` ready to drop into any new Python 3.12+ service.

```toml
# pyproject.toml — Complete Production Reference
[build-system]
requires = ["hatchling>=1.25"]
build-backend = "hatchling.build"

[project]
name = "orders-service"
version = "0.1.0"
description = "High-throughput order matching & settlement API"
readme = "README.md"
requires-python = ">=3.12"
dependencies = [
    "fastapi>=0.115.0",
    "uvicorn[standard]>=0.32.0",
    "pydantic>=2.9.0",
    "pydantic-settings>=2.6.0",
    "httpx>=0.27.2",
    "structlog>=24.4.0",
]

[project.scripts]
orders-api = "orders_service.cli:main"

[dependency-groups]
dev = [
    "pytest>=8.3.0",
    "pytest-asyncio>=0.24.0",
    "pytest-cov>=6.0.0",
    "pytest-xdist>=3.6.0",
    "ruff>=0.7.0",
    "mypy>=1.13.0",
    "hypothesis>=6.115.0",
    "time-machine>=2.16.0",
]

[tool.hatch.build.targets.wheel]
packages = ["src/orders_service"]

[tool.ruff]
target-version = "py312"
line-length = 100
src = ["src", "tests"]

[tool.ruff.lint]
select = ["E", "W", "F", "I", "B", "UP", "SIM", "ASYNC", "S", "RUF"]
ignore = ["E501"]

[tool.ruff.lint.per-file-ignores]
"tests/**/*.py" = ["S101", "S105", "S106"]

[tool.mypy]
python_version = "3.12"
strict = true
warn_unreachable = true
warn_unused_ignores = true
disallow_any_generics = true

[tool.pytest.ini_options]
testpaths = ["tests"]
asyncio_mode = "auto"
filterwarnings = ["error"]
addopts = "-ra --strict-markers --strict-config"

[tool.coverage.run]
branch = true
source = ["src/orders_service"]

[tool.coverage.report]
fail_under = 85
show_missing = true
```

```makefile
# justfile — Standardized Developer & CI Commands
set dotenv-load

default:
    @just --list

sync:
    uv sync --frozen

lint:
    uv run ruff check .
    uv run ruff format --check .

fix:
    uv run ruff check --fix .
    uv run ruff format .

typecheck:
    uv run mypy src tests

test:
    uv run pytest -n auto --cov=src/orders_service

ci: lint typecheck test
    @echo "All quality gates passed!"

build-docker tag="local":
    docker build --platform linux/amd64 -t orders-service:{{tag}} .
```

### 31.1 Pre-Commit Configuration (`.pre-commit-config.yaml`)

```yaml
repos:
  - repo: https://github.com/astral-sh/ruff-pre-commit
    rev: v0.7.2
    hooks:
      - id: ruff
        args: [--fix, --exit-non-zero-on-fix]
      - id: ruff-format
  - repo: https://github.com/astral-sh/uv-pre-commit
    rev: 0.5.1
    hooks:
      - id: uv-lock  # Fails commit if pyproject.toml changed without running `uv lock`
```

---

## 32. Build & Packaging Verification Script (Runnable)

```python
from __future__ import annotations

import subprocess
import sys
from pathlib import Path


def run_gate(cmd: list[str]) -> None:
    print(f"==> Running: {' '.join(cmd)}")
    proc = subprocess.run(cmd, check=False)
    if proc.returncode != 0:
        print(f"FAILED ({proc.returncode}): {' '.join(cmd)}", file=sys.stderr)
        sys.exit(proc.returncode)


def verify_release_readiness(dist_dir: Path = Path("dist")) -> None:
    """Run full local release verification: lint, typecheck, test, build, and wheel audit."""
    run_gate(["uv", "run", "ruff", "check", "."])
    run_gate(["uv", "run", "ruff", "format", "--check", "."])
    run_gate(["uv", "run", "mypy", "src"])
    run_gate(["uv", "run", "pytest", "-n", "auto"])
    run_gate(["uv", "build", "--clear"])

    wheels = list(dist_dir.glob("*.whl"))
    if not wheels:
        raise RuntimeError("uv build produced no .whl files")
    for whl in wheels:
        report = verify_wheel_integrity(whl)
        assert not report.mismatched_files, f"Corrupt RECORD entries: {report.mismatched_files}"
        assert not report.missing_from_record, f"Unrecorded files: {report.missing_from_record}"
        print(
            f"Verified {report.wheel_name}: {report.verified_hashes} files OK, "
            f"tags={report.wheel_tags}, scripts={report.console_scripts}"
        )


if __name__ == "__main__":
    verify_release_readiness()
```


---

## 33. PEP 723 Inline Script Metadata & `uvx` Ephemeral Tooling

Before PEP 723, single-file Python automation scripts required either a separate `requirements.txt` or polluting the system Python. **PEP 723** embeds dependencies directly in a `# /// script` comment block; `uv run script.py` automatically creates an isolated, cached ephemeral environment and executes the script with zero manual venv setup:

```python
# /// script
# requires-python = ">=3.12"
# dependencies = [
#     "httpx>=0.27.2",
#     "rich>=13.9.0",
# ]
# ///
"""Run with: `uv run check_endpoints.py` — no pyproject.toml or venv needed."""

from __future__ import annotations

import asyncio
import httpx
from rich.console import Console
from rich.table import Table


async def probe(client: httpx.AsyncClient, url: str) -> tuple[str, int, float]:
    resp = await client.get(url, timeout=3.0)
    return url, resp.status_code, resp.elapsed.total_seconds() * 1000.0


async def main() -> None:
    urls = ["https://httpbin.org/status/200", "https://httpbin.org/delay/1"]
    async with httpx.AsyncClient() as client:
        results = await asyncio.gather(*(probe(client, u) for u in urls))

    table = Table(title="Endpoint Health")
    table.add_column("URL")
    table.add_column("Status")
    table.add_column("Latency (ms)")
    for url, code, ms in results:
        table.add_row(url, str(code), f"{ms:.1f}")
    Console().print(table)


if __name__ == "__main__":
    asyncio.run(main())
```

### 33.1 `uv tool` vs `uvx` Quick Reference

| Command | Behavior | Use Case |
| :--- | :--- | :--- |
| `uvx ruff check .` | Runs `ruff` in an ephemeral cached venv (never touches project `.venv`) | One-off CLI execution in CI or local |
| `uv tool install mypy` | Installs `mypy` into `~/.local/bin` in its own isolated venv | Global developer CLI tools (`ruff`, `httpie`, `pre-commit`) |
| `uv tool upgrade --all` | Upgrades all globally installed `uv` tools | Routine toolchain maintenance |
| `uv python pin 3.12` | Writes `.python-version` so `uv` & team members share the exact minor version | Team & CI Python version alignment |

---

## 34. Advanced Type System Patterns: `ParamSpec`, `@overload` & `TypedDict`

When building decorators, SDKs, or middleware that must pass `mypy --strict` and `pyright`, three typing constructs solve 95% of real-world cases:

1. **`ParamSpec` (`[P, R]` in PEP 695):** Preserves the exact parameter signature of a wrapped function through a decorator (unlike `Callable[..., Any]`, which erases argument checking).
2. **`@overload`:** Expresses input-to-output type relationships (e.g., `parse(raw: str) -> dict` vs `parse(raw: bytes) -> list`).
3. **`TypedDict` with `Required` / `NotRequired`:** Types heterogeneous JSON dictionaries without runtime Pydantic overhead.

```python
from __future__ import annotations

import functools
import time
from collections.abc import Callable
from typing import NotRequired, Required, TypedDict, overload


# 1. PEP 695 ParamSpec decorator preserving full parameter & return types
def timed[**P, R](fn: Callable[P, R]) -> Callable[P, R]:
    @functools.wraps(fn)
    def wrapper(*args: P.args, **kwargs: P.kwargs) -> R:
        t0 = time.perf_counter()
        try:
            return fn(*args, **kwargs)
        finally:
            _elapsed_ms = (time.perf_counter() - t0) * 1000.0
    return wrapper


# 2. @overload for precise return-type narrowing
@overload
def coerce_ids(raw: str) -> int: ...
@overload
def coerce_ids(raw: list[str]) -> list[int]: ...


def coerce_ids(raw: str | list[str]) -> int | list[int]:
    if isinstance(raw, str):
        return int(raw)
    return [int(x) for x in raw]


# 3. TypedDict with mixed Required / NotRequired keys
class WebhookEvent(TypedDict):
    event_id: Required[str]
    event_type: Required[str]
    retry_count: NotRequired[int]
```

---

## 35. Docker Compose Local Production-Parity Stack (`compose.yml`)

```yaml
services:
  api:
    build:
      context: .
      dockerfile: Dockerfile
    ports:
      - "8000:8000"
    environment:
      DATABASE_URL: postgresql+psycopg://app:secret@postgres:5432/orders
      REDIS_URL: redis://redis:6379/0
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy
    read_only: true
    tmpfs:
      - /tmp
    security_opt:
      - no-new-privileges:true

  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: app
      POSTGRES_PASSWORD: secret
      POSTGRES_DB: orders
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U app -d orders"]
      interval: 5s
      timeout: 3s
      retries: 5
    volumes:
      - pgdata:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s
      timeout: 3s
      retries: 5

volumes:
  pgdata:
```


---

## 36. Vulnerability Auditing (`pip-audit`), Ruff SARIF Output & CI Release Gates

In regulated production pipelines, linting and type checking are paired with **automated CVE scanning** against the OSV / PyPI Advisory Database (`pip-audit`) and **SARIF** upload to GitHub Code Scanning:

```bash
# 1. Export locked dependencies and scan for known CVEs
uv export --frozen --no-hashes --no-dev -o requirements.lock.txt
uvx pip-audit -r requirements.lock.txt --strict --desc

# 2. Emit Ruff findings in GitHub Actions annotation or SARIF format
uv run ruff check . --output-format=sarif > ruff-results.sarif
```

### 36.1 Complete Python Build & Packaging Architecture Flow

```mermaid
 flowchart LR
    classDef cfg fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef step fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef out fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    CFG["pyproject.toml (PEP 518 / 621 / 735)"]:::cfg
    LOCK["uv lock (PubGrub SAT solver + HTTP Range METADATA)"]:::step
    LOCKFILE["uv.lock (cross-platform hashes + markers)"]:::cfg
    DEV["Local Dev: uv sync (hardlink from global cache -> .venv in <50ms)"]:::out
    CI["CI Quality: ruff check + ruff format --check + mypy --strict + pytest"]:::out
    BLD["Release: uv build (PEP 517 hatchling)"]:::step
    WHL["dist/*.whl (WHEEL + METADATA + SHA-256 RECORD + entry_points.txt)"]:::out
    DOC["Multi-stage Docker (--no-editable + UV_COMPILE_BYTECODE=1 -> slim/distroless)"]:::out

    CFG --> LOCK --> LOCKFILE
    LOCKFILE --> DEV
    LOCKFILE --> CI
    LOCKFILE --> BLD
    BLD --> WHL
    BLD --> DOC
```

### 36.2 Production Packaging & Containerization Sign-Off Checklist

| Category | Check | Verification Command |
| :--- | :--- | :--- |
| **Layout** | `src/` layout with `py.typed` marker | `uv build && python -m zipfile -l dist/*.whl \| grep py.typed` |
| **Lockfile** | `uv.lock` committed and matches `pyproject.toml` | `uv lock --check` |
| **Supply Chain** | Private packages pinned with `explicit = true` index | Inspect `[[tool.uv.index]]` in `pyproject.toml` |
| **Ruff** | `E,F,I,B,UP,SIM,ASYNC,S,RUF` enabled with 0 warnings | `uv run ruff check .` |
| **Typing** | `mypy --strict` passes with 0 `# type: ignore` leaks | `uv run mypy src` |
| **Docker** | Non-root UID `10001`, exec-form `CMD`, `--no-editable` | `docker inspect --format='{{.Config.User}} {{.Config.Cmd}}' img` |
| **CVEs** | Zero `HIGH`/`CRITICAL` vulnerabilities in deps or base OS | `trivy image img --severity HIGH,CRITICAL --exit-code 1` |

---

## 37. Reference: `uv` vs `pip` vs `poetry` Command Translation Table

| Action | Legacy `pip` + `venv` | `poetry` | Modern `uv` |
| :--- | :--- | :--- | :--- |
| Create project | `mkdir` + `python -m venv .venv` | `poetry new my-pkg` | `uv init --package my-pkg` |
| Install Python 3.12 | `pyenv install 3.12` | External (`pyenv`) | `uv python install 3.12` |
| Add dependency | `pip install httpx` + `pip freeze` | `poetry add httpx` | `uv add httpx` |
| Add dev dependency | `pip install -r dev-reqs.txt` | `poetry add --group dev pytest` | `uv add --dev pytest` |
| Sync exact lockfile | `pip-sync requirements.txt` | `poetry install --sync` | `uv sync --frozen` |
| Run CLI in project | `source .venv/bin/activate && pytest` | `poetry run pytest` | `uv run pytest` |
| Run one-off tool | `pipx run ruff` | `pipx run ruff` | `uvx ruff` |
| Build `.whl` + `.tar.gz` | `python -m build` | `poetry build` | `uv build` |


---

## 38. Debugging `uv` & Wheel Resolution Failures (Diagnostic Playbook)

When `uv lock` or `uv sync` fails in a large monorepo or behind a corporate proxy, use these exact diagnostic flags instead of guessing:

| Symptom | Diagnostic Command | What to Look For |
| :--- | :--- | :--- |
| PubGrub version conflict | `uv lock -v` | PubGrub prints the exact derivation tree showing which two packages require incompatible versions. |
| Corporate SSL / MITM proxy error | `uv sync --native-tls` | Tells `uv` to trust the OS certificate store instead of bundled `webpki-roots`. |
| Wheel missing for Python 3.12 / ARM64 | `uv lock --no-build-isolation` or check `Requires-Python` | An sdist-only dependency tried to compile Cython/Rust without a compiler in the container. |
| Stale cache corruption | `uv cache clean <pkg>` | Evicts only the affected package from `~/.cache/uv` without wiping all cached wheels. |
| Slow Docker layer rebuilds | `docker build --progress=plain .` | Verify `uv sync --frozen --no-install-project` hits `CACHED` when only `src/` changed. |

### 38.1 Generating Minimal Reproducible Lockfile Overrides

When a transitive dependency releases a broken version (or has a CVE) before upstream updates its bounds, use `[tool.uv] constraint-dependencies` or `override-dependencies` in `pyproject.toml`:

```toml
[tool.uv]
# Pin transitive dependency without waiting for intermediate library releases
constraint-dependencies = [
    "urllib3>=2.2.3",
    "cryptography>=43.0.1",
]
```

And to exclude a known-bad release globally across all resolvers:
```toml
[tool.uv]
exclude-newer = "2026-05-01T00:00:00Z" # Reproducible time-travel resolution for deterministic builds
```

### 38.2 Automated Wheel & Lockfile CI Check (`scripts/check_packaging.py`)

```python
from __future__ import annotations

import tomllib
from pathlib import Path


def validate_pyproject_policies(pyproject_path: Path = Path("pyproject.toml")) -> list[str]:
    """Enforce org-wide packaging & typing standards in CI."""
    data = tomllib.loads(pyproject_path.read_text(encoding="utf-8"))
    errors: list[str] = []

    project = data.get("project", {})
    if "requires-python" not in project:
        errors.append("Missing [project].requires-python")

    mypy_cfg = data.get("tool", {}).get("mypy", {})
    if not mypy_cfg.get("strict", False):
        errors.append("[tool.mypy].strict must be true")

    ruff_lint = data.get("tool", {}).get("ruff", {}).get("lint", {})
    selected = set(ruff_lint.get("select", []))
    for required_rule in ("E", "F", "I", "B", "UP", "S", "ASYNC"):
        if required_rule not in selected:
            errors.append(f"Ruff lint missing required rule category: {required_rule}")

    return errors


if __name__ == "__main__":
    issues = validate_pyproject_policies()
    if issues:
        raise SystemExit("\n".join(issues))
    print("pyproject.toml policy check passed.")
```


---

## 39. Python Build & Runtime Performance Tuning (`PYTHONOPTIMIZE`, `MALLOC_ARENA_MAX`, `uv` Bytecode)

| Tuning Lever | Setting | Effect in Production Containers |
| :--- | :--- | :--- |
| **`UV_COMPILE_BYTECODE=1`** | Build-time env var | Pre-compiles `.pyc` bytecode in Docker builder, cutting cold-start import latency by 30–50%. |
| **`PYTHONUNBUFFERED=1`** | Runtime env var | Flushes `stdout`/`stderr` immediately so Kubernetes/Docker logs never buffer on crash. |
| **`PYTHONFAULTHANDLER=1`** | Runtime env var | Prints C-level stack traces on `SIGSEGV`/`SIGABRT` (critical for C/Rust extensions). |
| **`MALLOC_ARENA_MAX=2`** | glibc env var | Caps per-thread glibc memory arenas, reducing RSS memory bloat by 20–40% in multi-threaded workers. |
| **`PYTHONSAFEPATH=1`** | Python 3.11+ env var | Prevents CWD from being prepended to `sys.path`, blocking local-file import hijacking. |

### 39.1 `pyproject.toml` Ruff & Mypy Quick-Diagnostic Commands

```bash
# Explain what a specific Ruff rule checks and why it matters
uv run ruff rule RUF006
uv run ruff rule ASYNC101

# Show every file mypy checks and why any file was skipped
uv run mypy src --verbose 2>&1 | head -n 40

# Inspect the exact resolved dependency tree for a package
uv tree --package fastapi
```


---

## 40. Cross-Platform Wheel Matrix (`manylinux`, `musllinux`, `win_amd64`, `macosx_arm64`)

When shipping C/Rust extensions (`maturin` or `cibuildwheel`), wheels are tagged by **Python ABI** (`cp312`) and **OS platform** (`manylinux_2_28_x86_64`, `musllinux_1_2_x86_64`, `macosx_11_0_arm64`, `win_amd64`).

| Platform Tag | Target OS / libc | Notes |
| :--- | :--- | :--- |
| `py3-none-any` | Any OS, pure Python | Zero native compilation; smallest wheel |
| `manylinux_2_17_x86_64` | Debian/Ubuntu/RHEL (`glibc >= 2.17`) | Standard Linux server wheel |
| `musllinux_1_2_x86_64` | Alpine Linux (`musl libc`) | Avoid Alpine for ML (`numpy`/`torch` often lack `musllinux` wheels!) |
| `macosx_11_0_arm64` | Apple Silicon (M1–M4) | Native arm64 macOS wheel |
| `win_amd64` | Windows 64-bit | Native x86_64 Windows wheel |


### 40.1 Verifying `manylinux` Compatibility with `auditwheel`
```bash
# On Linux CI, inspect and repair native shared library linkage inside a wheel
uvx auditwheel show dist/*.whl
uvx auditwheel repair dist/*.whl -w wheelhouse/
```

### 40.2 Verifying Editable vs Non-Editable Wheel Installs in `.venv`
```bash
# Confirm site-packages contains the actual package (non-editable) rather than a .pth link
python -c "import orders_service, pathlib; p = pathlib.Path(orders_service.__file__); print(p, 'editable=' + str('src' in p.parts))"
```
