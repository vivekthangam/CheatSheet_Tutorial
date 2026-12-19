| [🏠 Back to Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 27: Unit Testing, Pytest & Mocking](27_unit_testing_pytest_and_mocking.md) | [🏠 Back to Home](../README.md) |
| :--- | :--- | :--- |

# 🚀 Module 28: Full End-to-End Real-Time Production AI/ML Platform Capstone (`ChurnGuard AI`)

## Detailed Plain-English Explanation (Start Here!)

This capstone project (`ChurnGuard AI`) brings together everything from Modules 01–27 into **one realistic, production-style software and AI system**. Its goal is simple: **predict which customers are likely to cancel their subscription ("churn")** and serve those risk scores both live via a web API and in scheduled background batches.

Here is what each piece does in plain English:
* **Data Cleaning / ETL (`Polars`)**: Raw customer billing and support logs are messy. Polars reads huge CSV/Parquet files and cleans, joins, and aggregates them into neat feature tables at high speed.
* **Data Exploration / EDA (`NumPy` + `Matplotlib`)**: Before training any AI model, we compute summary statistics (averages, correlations) and draw charts to spot bad data or strong signals.
* **Model Training (`Scikit-Learn` & `PyTorch`)**: We train two models—a fast, interpretable baseline (`LogisticRegression`) and a neural network (`ChurnMLP`)—measure how accurate they are, and save the trained model files to disk.
* **Live Prediction Web API (`FastAPI` + `Pydantic v2`)**: A web service that accepts a customer's JSON profile, checks that every field is valid, runs the saved model, and returns a churn probability in under 10 milliseconds.
* **Database & Schema History (`SQLAlchemy 2.0` + `Alembic`)**: Every prediction is logged to PostgreSQL so you have an audit trail, and Alembic tracks database table changes safely over time.
* **Background Job Queue (`Celery` + `Redis`)**: Scoring 100,000 customers or retraining a model takes too long for a web request, so Celery + Redis run those heavy jobs in separate background workers.
* **Operations CLI & Engineering Tooling (`Typer` + `Rich`, `uv`, `Ruff`, `pytest`, `Docker`)**: A clean terminal command-line tool for operators, fast dependency management, automated linting/type-checking, unit/API tests, and container packaging.

> New to terms like **Zero-Copy Arrow**, **SIMD**, **Backpropagation**, or **ASGI**? See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for quick everyday definitions.

---

## For Java Developers

If you are coming from **Java Enterprise (Spring Boot, Hibernate/JPA, Flyway, Maven/Gradle, JUnit 5, Spark/DJL)**, this capstone maps each familiar Java layer to its modern Python production equivalent—combining fast Rust/C-backed data tools (`Polars`, `PyTorch`, `pydantic-core`) with async Python web services (`FastAPI`). See the full layer-by-layer comparison table in Section 1 below.

---

## 📑 Table of Contents

1. [System Architecture & Java Enterprise Comparison](#1-system-architecture--java-enterprise-comparison)
2. [Without-Library vs. With-Library Stack](#2-without-library-vs-with-library-stack)
3. [Project Layout & `pyproject.toml` (`uv`, `Ruff`, `mypy`)](#3-project-layout--pyprojecttoml-uv-ruff-mypy)
4. [Layer 1: Typed Settings & Pydantic v2 Contracts (`config.py`, `schemas.py`)](#4-layer-1-typed-settings--pydantic-v2-contracts-configpy-schemaspy)
5. [Layer 2: High-Performance Polars ETL Pipeline (`etl.py`)](#5-layer-2-high-performance-polars-etl-pipeline-etlpy)
6. [Layer 3: NumPy & Matplotlib Exploratory Data Analysis (`eda.py`)](#6-layer-3-numpy--matplotlib-exploratory-data-analysis-edapy)
7. [Layer 4: Scikit-Learn Baseline & PyTorch Deep Learning Training (`model.py`, `train.py`)](#7-layer-4-scikit-learn-baseline--pytorch-deep-learning-training-modelpy-trainpy)
8. [Layer 5: SQLAlchemy 2.0 ORM & Alembic Migrations (`db.py`, `alembic`)](#8-layer-5-sqlalchemy-20-orm--alembic-migrations-dbpy-alembic)
9. [Layer 6: Celery + Redis Async Batch & Retraining Workers (`worker.py`)](#9-layer-6-celery--redis-async-batch--retraining-workers-workerpy)
10. [Layer 7: FastAPI Real-Time Inference & Job API (`api.py`)](#10-layer-7-fastapi-real-time-inference--job-api-apipy)
11. [Layer 8: Typer + Rich Operations CLI (`cli.py`)](#11-layer-8-typer--rich-operations-cli-clipy)
12. [Layer 9: Production `pytest` Suite (`tests/`)](#12-layer-9-production-pytest-suite-tests)
13. [Internals, Performance Benchmarks & Production Deployment Checklist](#13-internals-performance-benchmarks--production-deployment-checklist)

---

## 1. System Architecture & Java Enterprise Comparison

**`ChurnGuard AI`** is an end-to-end customer churn prediction and risk-scoring platform:
1. **Ingests** raw customer billing & support CSV/Parquet events via **Polars** (`LazyFrame`).
2. **Analyzes** feature distributions and correlations via **NumPy** + **Matplotlib**.
3. **Trains** both a **Scikit-Learn** baseline (`LogisticRegression`) and a **PyTorch** neural network (`ChurnMLP`), logging ROC-AUC and persisting artifacts.
4. **Serves** sub-10ms real-time predictions via **FastAPI** + **Pydantic v2**, auditing every prediction in **PostgreSQL** via **SQLAlchemy 2.0** (schema managed by **Alembic**).
5. **Offloads** heavy batch scoring and retraining jobs to **Celery + Redis**.
6. **Operates** seamlessly via a **Typer + Rich** CLI and ships in a multi-stage **`uv` Docker** image verified by **`pytest`**.

```mermaid
flowchart LR
    classDef data fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef compute fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef svc fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    CSV["Raw Events CSV"]:::data --> POL["Polars LazyFrame ETL (Rust/Arrow)"]:::compute --> FEAT["Features (Parquet)"]:::data
    CLI["Typer + Rich CLI (Ops & Trigger)"]:::svc --> API["FastAPI Inference API (Pydantic v2)"]:::svc
    MODEL["PyTorch + Sklearn Model Artifacts"]:::compute --> API
    FEAT --> API
    API --> PG["PostgreSQL + SQLAlchemy 2 (Alembic Migrations)"]:::data
    API --> CEL["Redis Broker + Celery Worker (Async Batch Scoring & Retrain)"]:::compute
```

### Java Enterprise vs. Python AI/ML Stack Mapping

| Layer | Java Enterprise Equivalent | `ChurnGuard AI` (Python) |
| :--- | :--- | :--- |
| **Build & Lint** | Maven/Gradle + Checkstyle | `uv` + `pyproject.toml` + `Ruff` + `mypy` |
| **Config & Validation** | Spring `@ConfigurationProperties` + Jakarta Validation | `pydantic-settings` + `pydantic` v2 |
| **Batch ETL** | Apache Spark (Java/Scala) | `polars` (`LazyFrame` + Apache Arrow) |
| **Numerical & Charts** | ND4J + JFreeChart | `numpy` + `matplotlib` |
| **ML & Deep Learning** | Tribuo + Deep Java Library (DJL) | `scikit-learn` + `PyTorch` |
| **Web API** | Spring Boot Web / WebFlux | `FastAPI` + `Uvicorn` |
| **ORM & Migrations** | Hibernate/JPA + Flyway/Liquibase | `SQLAlchemy 2.0` + `Alembic` |
| **Async Task Queue** | Spring `@Async` / RabbitMQ Consumer | `Celery` + `Redis` |
| **CLI** | Picocli | `Typer` + `Rich` |
| **Testing** | JUnit 5 + Mockito + `@WebMvcTest` | `pytest` + `unittest.mock` + `TestClient` |

---

## 2. Without-Library vs. With-Library Stack

Why use this integrated stack instead of pure-Python stdlib (`csv`, `math`, `http.server`, `sqlite3`, `threading`)?
* **Polars vs. `csv` module:** Python's built-in `csv` module reads and processes one row at a time in pure Python loops. Polars runs vectorized Rust code across all CPU cores on Apache Arrow memory, making data cleaning ~30–80x faster on large datasets. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for **Apache Arrow** & **SIMD**.)*
* **PyTorch/Sklearn vs. manual gradient descent:** Writing matrix math and backpropagation by hand in pure Python is slow and error-prone. Scikit-Learn and PyTorch run on optimized C++/BLAS/CUDA kernels, compute gradients automatically (`autograd`), and provide battle-tested metrics and preprocessing pipelines.
* **FastAPI + Pydantic v2 vs. `http.server`:** Python's built-in `http.server` is single-threaded, has no request validation, and isn't meant for production. FastAPI uses Rust-powered `pydantic-core` for fast JSON validation, handles concurrent async requests via ASGI, and generates interactive Swagger/OpenAPI docs automatically.
* **Celery vs. `threading`:** In-memory Python threads disappear if your API server restarts or crashes, and they cannot scale across multiple machines. Celery stores pending jobs in a persistent Redis broker, retries failed jobs with exponential backoff, and lets you scale worker containers independently.

---

## 3. Project Layout & `pyproject.toml` (`uv`, `Ruff`, `mypy`)

```text
churnguard-ai/
├── pyproject.toml
├── alembic.ini
├── alembic/
│   ├── env.py
│   └── versions/
│       └── 001_initial_tables.py
├── src/
│   └── churnguard/
│       ├── __init__.py
│       ├── py.typed
│       ├── config.py
│       ├── schemas.py
│       ├── etl.py
│       ├── eda.py
│       ├── model.py
│       ├── train.py
│       ├── db.py
│       ├── worker.py
│       ├── api.py
│       └── cli.py
└── tests/
    ├── conftest.py
    ├── test_etl.py
    ├── test_model.py
    └── test_api.py
```

```toml
# pyproject.toml
[build-system]
requires = ["hatchling>=1.25.0"]
build-backend = "hatchling.build"

[project]
name = "churnguard-ai"
version = "1.0.0"
description = "End-to-End Real-Time Production AI/ML Churn Platform"
requires-python = ">=3.12"
dependencies = [
    "polars>=1.12.0",
    "numpy>=2.1.0",
    "matplotlib>=3.9.0",
    "scikit-learn>=1.5.0",
    "torch>=2.5.0",
    "joblib>=1.4.0",
    "pydantic>=2.9.0",
    "pydantic-settings>=2.5.0",
    "fastapi>=0.115.0",
    "uvicorn[standard]>=0.32.0",
    "sqlalchemy>=2.0.35",
    "alembic>=1.14.0",
    "celery[redis]>=5.4.0",
    "typer>=0.13.0",
    "rich>=13.9.0",
]

[project.scripts]
churnguard = "churnguard.cli:app"

[dependency-groups]
dev = [
    "pytest>=8.3.0",
    "pytest-cov>=6.0.0",
    "httpx>=0.27.0",
    "ruff>=0.7.0",
    "mypy>=1.13.0",
]

[tool.hatch.build.targets.wheel]
packages = ["src/churnguard"]

[tool.ruff]
target-version = "py312"
line-length = 100
src = ["src", "tests"]

[tool.ruff.lint]
select = ["E", "F", "I", "B", "UP", "SIM", "RUF"]

[tool.pytest.ini_options]
testpaths = ["tests"]
addopts = "-ra -q"
```

---

## 4. Layer 1: Typed Settings & Pydantic v2 Contracts (`config.py`, `schemas.py`)

* **I/O:** Environment variables / JSON payloads $\to$ strongly typed, validated Python objects.

```python
# src/churnguard/config.py
from __future__ import annotations

from pathlib import Path
from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Centralized typed configuration (12-Factor App)."""

    model_config = SettingsConfigDict(env_prefix="CHURNGUARD_", env_file=".env")

    app_name: str = "ChurnGuard AI"
    database_url: str = "sqlite:///./churnguard.db"
    redis_url: str = "redis://localhost:6379/0"
    artifacts_dir: Path = Path("artifacts")
    model_threshold: float = Field(default=0.5, ge=0.0, le=1.0)


settings = Settings()
```

```python
# src/churnguard/schemas.py
from __future__ import annotations

from datetime import datetime
from pydantic import BaseModel, ConfigDict, Field


class CustomerFeatures(BaseModel):
    """Input payload for real-time churn inference."""

    model_config = ConfigDict(str_strip_whitespace=True)

    customer_id: str = Field(min_length=1, max_length=64)
    tenure_months: int = Field(ge=0, le=240)
    monthly_spend: float = Field(ge=0.0, le=100_000.0)
    support_tickets_30d: int = Field(ge=0, le=500)
    days_since_last_login: int = Field(ge=0, le=3650)


class PredictionResponse(BaseModel):
    """Output contract returned by POST /v1/predict."""

    customer_id: str
    churn_probability: float = Field(ge=0.0, le=1.0)
    risk_tier: str
    model_version: str
    scored_at: datetime


class BatchJobAccepted(BaseModel):
    """Output contract returned by POST /v1/batch-score."""

    job_id: str
    status: str
    input_path: str
```

---

## 5. Layer 2: High-Performance Polars ETL Pipeline (`etl.py`)

* **Description:** Reads raw CSV events lazily, filters invalid rows, engineers domain features (`spend_per_ticket`, `inactivity_ratio`), and writes compressed Parquet.
* **I/O:** `raw_csv: Path, out_parquet: Path -> pl.DataFrame`

```python
# src/churnguard/etl.py
from __future__ import annotations

from pathlib import Path
import polars as pl


FEATURE_COLUMNS: tuple[str, ...] = (
    "tenure_months",
    "monthly_spend",
    "support_tickets_30d",
    "days_since_last_login",
    "spend_per_ticket",
    "inactivity_ratio",
)


def run_etl_pipeline(raw_csv: Path, out_parquet: Path) -> pl.DataFrame:
    """
    Lazy Polars ETL pipeline with predicate pushdown & feature engineering.
    Executes in Rust across all CPU cores before materializing to Parquet.
    """
    out_parquet.parent.mkdir(parents=True, exist_ok=True)

    lazy_df = (
        pl.scan_csv(raw_csv)
        # Filter out corrupt/negative records (pushed down to CSV scanner!)
        .filter(
            (pl.col("tenure_months") >= 0)
            & (pl.col("monthly_spend") >= 0.0)
            & (pl.col("churned").is_in([0, 1]))
        )
        # Fill missing optional values cleanly
        .with_columns([
            pl.col("support_tickets_30d").fill_null(0).cast(pl.Int64),
            pl.col("days_since_last_login").fill_null(0).cast(pl.Int64),
        ])
        # Engineer domain features
        .with_columns([
            (pl.col("monthly_spend") / (pl.col("support_tickets_30d") + 1.0)).alias(
                "spend_per_ticket"
            ),
            (pl.col("days_since_last_login") / ((pl.col("tenure_months") + 1.0) * 30.0)).alias(
                "inactivity_ratio"
            ),
        ])
    )

    df = lazy_df.collect()
    df.write_parquet(out_parquet, compression="zstd")
    return df
```

---

## 6. Layer 3: NumPy & Matplotlib Exploratory Data Analysis (`eda.py`)

* **Description:** Computes vectorized summary statistics (mean, p95, correlation with `churned`) using NumPy and renders a 2-panel diagnostic PNG report with Matplotlib (`Agg` headless backend for servers/Docker).
* **I/O:** `parquet_path: Path, report_png: Path -> dict[str, float]`

```python
# src/churnguard/eda.py
from __future__ import annotations

from pathlib import Path
import matplotlib

# Force non-interactive backend so EDA works inside headless Docker containers
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import polars as pl


def generate_eda_report(parquet_path: Path, report_png: Path) -> dict[str, float]:
    """Compute NumPy diagnostics and export a 2-panel Matplotlib EDA figure."""
    df = pl.read_parquet(parquet_path)
    spend = df["monthly_spend"].to_numpy()
    tickets = df["support_tickets_30d"].to_numpy()
    churned = df["churned"].to_numpy()

    stats = {
        "row_count": float(len(df)),
        "churn_rate": float(np.mean(churned)),
        "spend_mean": float(np.mean(spend)),
        "spend_p95": float(np.percentile(spend, 95)),
        "tickets_churn_corr": float(np.corrcoef(tickets, churned)[0, 1]),
    }

    report_png.parent.mkdir(parents=True, exist_ok=True)
    fig, axes = plt.subplots(1, 2, figsize=(11, 4.5), dpi=120)

    # Panel 1: Monthly Spend distribution by Churn status
    axes[0].hist(spend[churned == 0], bins=25, alpha=0.65, label="Retained (0)", color="#2b7bba")
    axes[0].hist(spend[churned == 1], bins=25, alpha=0.65, label="Churned (1)", color="#d9534f")
    axes[0].set_title("Monthly Spend Distribution")
    axes[0].set_xlabel("Monthly Spend ($)")
    axes[0].set_ylabel("Customers")
    axes[0].legend()

    # Panel 2: Mean Support Tickets by Churn status
    means = [float(np.mean(tickets[churned == 0])), float(np.mean(tickets[churned == 1]))]
    axes[1].bar(["Retained (0)", "Churned (1)"], means, color=["#2b7bba", "#d9534f"])
    axes[1].set_title(f"Avg 30d Support Tickets (corr={stats['tickets_churn_corr']:.2f})")
    axes[1].set_ylabel("Mean Tickets")

    plt.tight_layout()
    fig.savefig(report_png)
    plt.close(fig)
    return stats
```

---

## 7. Layer 4: Scikit-Learn Baseline & PyTorch Deep Learning Training (`model.py`, `train.py`)

* **Description:** Defines `ChurnMLP` (PyTorch `nn.Module` with BatchNorm + Dropout), trains both a Scikit-Learn `LogisticRegression` baseline and `ChurnMLP` with `AdamW` + `BCEWithLogitsLoss`, compares ROC-AUC, and saves `churn_mlp.pt` + `scaler.joblib`.

```python
# src/churnguard/model.py
from __future__ import annotations

import torch
import torch.nn as nn


class ChurnMLP(nn.Module):
    """Feed-forward tabular neural network outputting raw churn logits."""

    def __init__(self, in_features: int = 6, hidden_dim: int = 32) -> None:
        super().__init__()
        self.net = nn.Sequential(
            nn.Linear(in_features, hidden_dim),
            nn.BatchNorm1d(hidden_dim),
            nn.ReLU(),
            nn.Dropout(0.15),
            nn.Linear(hidden_dim, hidden_dim // 2),
            nn.ReLU(),
            nn.Linear(hidden_dim // 2, 1),
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return self.net(x).squeeze(-1)


def compute_engineered_features(
    tenure_months: int,
    monthly_spend: float,
    support_tickets_30d: int,
    days_since_last_login: int,
) -> list[float]:
    """Single source of truth for online inference feature engineering (matches Polars ETL!)."""
    spend_per_ticket = monthly_spend / (support_tickets_30d + 1.0)
    inactivity_ratio = days_since_last_login / ((tenure_months + 1.0) * 30.0)
    return [
        float(tenure_months),
        float(monthly_spend),
        float(support_tickets_30d),
        float(days_since_last_login),
        float(spend_per_ticket),
        float(inactivity_ratio),
    ]
```

```python
# src/churnguard/train.py
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
import joblib
import numpy as np
import polars as pl
import torch
import torch.nn as nn
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import roc_auc_score
from sklearn.model_selection import train_test_split
from sklearn.preprocessing import StandardScaler

from churnguard.etl import FEATURE_COLUMNS
from churnguard.model import ChurnMLP


@dataclass(frozen=True)
class TrainingMetrics:
    sklearn_auc: float
    pytorch_auc: float
    model_path: Path
    scaler_path: Path


def train_models(parquet_path: Path, artifacts_dir: Path, epochs: int = 25) -> TrainingMetrics:
    """Train Scikit-Learn baseline + PyTorch ChurnMLP and persist artifacts."""
    artifacts_dir.mkdir(parents=True, exist_ok=True)
    df = pl.read_parquet(parquet_path)

    x = df.select(list(FEATURE_COLUMNS)).to_numpy().astype(np.float32)
    y = df["churned"].to_numpy().astype(np.float32)

    x_train, x_val, y_train, y_val = train_test_split(
        x, y, test_size=0.2, random_state=42, stratify=y
    )

    scaler = StandardScaler()
    x_train_s = scaler.fit_transform(x_train).astype(np.float32)
    x_val_s = scaler.transform(x_val).astype(np.float32)

    # 1. Scikit-Learn Baseline
    baseline = LogisticRegression(max_iter=500, random_state=42)
    baseline.fit(x_train_s, y_train)
    sklearn_probs = baseline.predict_proba(x_val_s)[:, 1]
    sklearn_auc = float(roc_auc_score(y_val, sklearn_probs))

    # 2. PyTorch Neural Network
    torch.manual_seed(42)
    model = ChurnMLP(in_features=x_train_s.shape[1])
    optimizer = torch.optim.AdamW(model.parameters(), lr=1e-2, weight_decay=1e-4)
    criterion = nn.BCEWithLogitsLoss()

    x_t = torch.from_numpy(x_train_s)
    y_t = torch.from_numpy(y_train)
    x_v = torch.from_numpy(x_val_s)

    model.train()
    for _ in range(epochs):
        optimizer.zero_grad()
        logits = model(x_t)
        loss = criterion(logits, y_t)
        loss.backward()
        optimizer.step()

    model.eval()
    with torch.no_grad():
        val_probs = torch.sigmoid(model(x_v)).numpy()
    pytorch_auc = float(roc_auc_score(y_val, val_probs))

    model_path = artifacts_dir / "churn_mlp.pt"
    scaler_path = artifacts_dir / "scaler.joblib"
    torch.save(model.state_dict(), model_path)
    joblib.dump(scaler, scaler_path)

    return TrainingMetrics(
        sklearn_auc=sklearn_auc,
        pytorch_auc=pytorch_auc,
        model_path=model_path,
        scaler_path=scaler_path,
    )
```


---

## 8. Layer 5: SQLAlchemy 2.0 ORM & Alembic Migrations (`db.py`, `alembic`)

In Java, you use JPA/Hibernate entities + Flyway/Liquibase SQL migrations. In Python, **SQLAlchemy 2.0** provides `Mapped[T]` + `mapped_column()` type-safe ORM models, and **Alembic** auto-generates versioned schema migrations.

```python
# src/churnguard/db.py
from __future__ import annotations

from collections.abc import Iterator
from datetime import UTC, datetime
from sqlalchemy import DateTime, Float, Integer, String, create_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column, sessionmaker

from churnguard.config import settings


class Base(DeclarativeBase):
    pass


class PredictionLog(Base):
    """Audit log of every real-time churn prediction served by FastAPI."""

    __tablename__ = "prediction_logs"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    customer_id: Mapped[str] = mapped_column(String(64), index=True, nullable=False)
    churn_probability: Mapped[float] = mapped_column(Float, nullable=False)
    risk_tier: Mapped[str] = mapped_column(String(16), nullable=False)
    model_version: Mapped[str] = mapped_column(String(32), nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), default=lambda: datetime.now(UTC), nullable=False
    )


class TrainingRun(Base):
    """Tracks model training experiments & ROC-AUC metrics."""

    __tablename__ = "training_runs"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    sklearn_auc: Mapped[float] = mapped_column(Float, nullable=False)
    pytorch_auc: Mapped[float] = mapped_column(Float, nullable=False)
    artifact_path: Mapped[str] = mapped_column(String(255), nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), default=lambda: datetime.now(UTC), nullable=False
    )


engine = create_engine(settings.database_url, pool_pre_ping=True)
SessionLocal = sessionmaker(bind=engine, autoflush=False, autocommit=False)


def get_db() -> Iterator[Session]:
    """FastAPI dependency yielding a scoped SQLAlchemy Session."""
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
```

### 8.1 Alembic Migration (`alembic/versions/001_initial_tables.py`)

```python
# alembic/versions/001_initial_tables.py
"""Initial prediction_logs and training_runs tables.

Revision ID: 001_initial
Create Date: 2026-01-15
"""
from alembic import op
import sqlalchemy as sa

revision = "001_initial"
down_revision = None
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "prediction_logs",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("customer_id", sa.String(length=64), nullable=False),
        sa.Column("churn_probability", sa.Float(), nullable=False),
        sa.Column("risk_tier", sa.String(length=16), nullable=False),
        sa.Column("model_version", sa.String(length=32), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.PrimaryKeyConstraint("id"),
    )
    op.create_index("ix_prediction_logs_customer_id", "prediction_logs", ["customer_id"])

    op.create_table(
        "training_runs",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("sklearn_auc", sa.Float(), nullable=False),
        sa.Column("pytorch_auc", sa.Float(), nullable=False),
        sa.Column("artifact_path", sa.String(length=255), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.PrimaryKeyConstraint("id"),
    )


def downgrade() -> None:
    op.drop_table("training_runs")
    op.drop_index("ix_prediction_logs_customer_id", table_name="prediction_logs")
    op.drop_table("prediction_logs")
```

Run migrations in production: `uv run alembic upgrade head`.

---

## 9. Layer 6: Celery + Redis Async Batch & Retraining Workers (`worker.py`)

* **Description:** Offloads CPU-intensive batch scoring and model retraining out of the FastAPI event loop into Redis-backed Celery workers with automatic retries.

```python
# src/churnguard/worker.py
from __future__ import annotations

from pathlib import Path
from celery import Celery
import joblib
import numpy as np
import polars as pl
import torch

from churnguard.config import settings
from churnguard.db import SessionLocal, TrainingRun
from churnguard.etl import FEATURE_COLUMNS, run_etl_pipeline
from churnguard.model import ChurnMLP
from churnguard.train import train_models

celery_app = Celery(
    "churnguard_worker",
    broker=settings.redis_url,
    backend=settings.redis_url,
)
celery_app.conf.update(
    task_serializer="json",
    result_serializer="json",
    accept_content=["json"],
    task_acks_late=True,  # Re-queue task if worker crashes mid-execution
    worker_prefetch_multiplier=1,
)


@celery_app.task(
    name="churnguard.batch_score",
    bind=True,
    autoretry_for=(OSError,),
    retry_backoff=True,
    max_retries=3,
)
def batch_score_task(self, input_parquet: str, output_parquet: str) -> dict[str, object]:
    """Score an entire Parquet dataset in vectorized batches."""
    df = pl.read_parquet(input_parquet)
    scaler = joblib.load(settings.artifacts_dir / "scaler.joblib")
    model = ChurnMLP(in_features=len(FEATURE_COLUMNS))
    model.load_state_dict(
        torch.load(settings.artifacts_dir / "churn_mlp.pt", weights_only=True)
    )
    model.eval()

    x = df.select(list(FEATURE_COLUMNS)).to_numpy().astype(np.float32)
    x_scaled = scaler.transform(x).astype(np.float32)
    with torch.no_grad():
        probs = torch.sigmoid(model(torch.from_numpy(x_scaled))).numpy()

    scored_df = df.with_columns(pl.Series("churn_probability", probs))
    Path(output_parquet).parent.mkdir(parents=True, exist_ok=True)
    scored_df.write_parquet(output_parquet)
    return {"rows_scored": len(scored_df), "output_parquet": output_parquet}


@celery_app.task(name="churnguard.retrain_pipeline")
def retrain_pipeline_task(raw_csv: str) -> dict[str, object]:
    """End-to-end async ETL + Retraining + DB audit logging."""
    parquet_path = settings.artifacts_dir / "features.parquet"
    run_etl_pipeline(Path(raw_csv), parquet_path)
    metrics = train_models(parquet_path, settings.artifacts_dir)

    with SessionLocal() as db:
        db.add(
            TrainingRun(
                sklearn_auc=metrics.sklearn_auc,
                pytorch_auc=metrics.pytorch_auc,
                artifact_path=str(metrics.model_path),
            )
        )
        db.commit()

    return {
        "sklearn_auc": metrics.sklearn_auc,
        "pytorch_auc": metrics.pytorch_auc,
    }
```

---

## 10. Layer 7: FastAPI Real-Time Inference & Job API (`api.py`)

* **Description:** Loads `ChurnMLP` and `StandardScaler` **once** at startup via FastAPI `lifespan`, serves `/v1/predict` with SQLAlchemy audit logging, and dispatches async Celery jobs via `/v1/batch-score`.

```python
# src/churnguard/api.py
from __future__ import annotations

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from dataclasses import dataclass
from datetime import UTC, datetime
import joblib
import numpy as np
import torch
from celery.result import AsyncResult
from fastapi import Depends, FastAPI, HTTPException, status
from sqlalchemy.orm import Session

from churnguard.config import settings
from churnguard.db import Base, PredictionLog, engine, get_db
from churnguard.etl import FEATURE_COLUMNS
from churnguard.model import ChurnMLP, compute_engineered_features
from churnguard.schemas import BatchJobAccepted, CustomerFeatures, PredictionResponse
from churnguard.worker import batch_score_task, celery_app


@dataclass
class ModelBundle:
    model: ChurnMLP
    scaler: object
    version: str = "pytorch-mlp-v1"


_bundle: ModelBundle | None = None


def get_model_bundle() -> ModelBundle:
    if _bundle is None:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="Model artifacts are not loaded yet.",
        )
    return _bundle


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    """Load PyTorch model & scaler once on startup (like Spring @PostConstruct)."""
    global _bundle
    Base.metadata.create_all(bind=engine)
    model_path = settings.artifacts_dir / "churn_mlp.pt"
    scaler_path = settings.artifacts_dir / "scaler.joblib"

    if model_path.exists() and scaler_path.exists():
        model = ChurnMLP(in_features=len(FEATURE_COLUMNS))
        model.load_state_dict(torch.load(model_path, weights_only=True))
        model.eval()
        scaler = joblib.load(scaler_path)
        _bundle = ModelBundle(model=model, scaler=scaler)

    yield
    _bundle = None


app = FastAPI(title=settings.app_name, version="1.0.0", lifespan=lifespan)


@app.get("/health")
def health() -> dict[str, object]:
    return {"status": "ok", "model_loaded": _bundle is not None}


@app.post("/v1/predict", response_model=PredictionResponse)
def predict_churn(
    payload: CustomerFeatures,
    db: Session = Depends(get_db),
    bundle: ModelBundle = Depends(get_model_bundle),
) -> PredictionResponse:
    raw_vec = compute_engineered_features(
        tenure_months=payload.tenure_months,
        monthly_spend=payload.monthly_spend,
        support_tickets_30d=payload.support_tickets_30d,
        days_since_last_login=payload.days_since_last_login,
    )
    x_scaled = bundle.scaler.transform(np.asarray([raw_vec], dtype=np.float32)).astype(np.float32)  # type: ignore[attr-defined]

    with torch.no_grad():
        prob = float(torch.sigmoid(bundle.model(torch.from_numpy(x_scaled))).item())

    tier = "HIGH" if prob >= 0.7 else ("MEDIUM" if prob >= 0.4 else "LOW")

    db.add(
        PredictionLog(
            customer_id=payload.customer_id,
            churn_probability=prob,
            risk_tier=tier,
            model_version=bundle.version,
        )
    )
    db.commit()

    return PredictionResponse(
        customer_id=payload.customer_id,
        churn_probability=round(prob, 4),
        risk_tier=tier,
        model_version=bundle.version,
        scored_at=datetime.now(UTC),
    )


@app.post(
    "/v1/batch-score",
    response_model=BatchJobAccepted,
    status_code=status.HTTP_202_ACCEPTED,
)
def trigger_batch_score(input_parquet: str, output_parquet: str) -> BatchJobAccepted:
    task = batch_score_task.delay(input_parquet, output_parquet)
    return BatchJobAccepted(job_id=task.id, status="QUEUED", input_path=input_parquet)


@app.get("/v1/jobs/{job_id}")
def get_job_status(job_id: str) -> dict[str, object]:
    result = AsyncResult(job_id, app=celery_app)
    return {
        "job_id": job_id,
        "state": result.state,
        "result": result.result if result.ready() else None,
    }
```

---

## 11. Layer 8: Typer + Rich Operations CLI (`cli.py`)

* **Description:** Single unified CLI (`churnguard`) for generating synthetic demo data, running Polars ETL, Matplotlib EDA, PyTorch training, and launching Uvicorn.

```python
# src/churnguard/cli.py
from __future__ import annotations

from pathlib import Path
import numpy as np
import polars as pl
from rich.console import Console
from rich.table import Table
import typer
import uvicorn

from churnguard.config import settings
from churnguard.eda import generate_eda_report
from churnguard.etl import run_etl_pipeline
from churnguard.train import train_models

app = typer.Typer(name="churnguard", help="ChurnGuard AI Operations CLI")
console = Console()


@app.command()
def seed_data(
    output_csv: Path = Path("data/raw_customers.csv"),
    rows: int = 2000,
) -> None:
    """Generate realistic synthetic customer churn data for local testing."""
    rng = np.random.default_rng(42)
    tenure = rng.integers(1, 60, size=rows)
    spend = np.round(rng.uniform(20.0, 300.0, size=rows), 2)
    tickets = rng.poisson(1.8, size=rows)
    inactive_days = rng.integers(0, 90, size=rows)

    # Higher tickets & inactivity -> higher churn probability
    logit = -2.2 + 0.45 * tickets + 0.03 * inactive_days - 0.02 * tenure
    probs = 1.0 / (1.0 + np.exp(-logit))
    churned = (rng.random(rows) < probs).astype(int)

    output_csv.parent.mkdir(parents=True, exist_ok=True)
    pl.DataFrame({
        "customer_id": [f"CUST-{i:05d}" for i in range(rows)],
        "tenure_months": tenure,
        "monthly_spend": spend,
        "support_tickets_30d": tickets,
        "days_since_last_login": inactive_days,
        "churned": churned,
    }).write_csv(output_csv)
    console.print(f"[green]Generated {rows:,} rows at {output_csv}[/green]")


@app.command()
def pipeline(raw_csv: Path = Path("data/raw_customers.csv")) -> None:
    """Run Polars ETL -> NumPy/Matplotlib EDA -> Sklearn + PyTorch Training."""
    parquet_path = settings.artifacts_dir / "features.parquet"
    eda_png = settings.artifacts_dir / "eda_report.png"

    with console.status("[bold cyan]Running Polars ETL...[/bold cyan]"):
        df = run_etl_pipeline(raw_csv, parquet_path)

    with console.status("[bold cyan]Generating EDA Report...[/bold cyan]"):
        stats = generate_eda_report(parquet_path, eda_png)

    with console.status("[bold cyan]Training Sklearn & PyTorch models...[/bold cyan]"):
        metrics = train_models(parquet_path, settings.artifacts_dir)

    table = Table(title="ChurnGuard Training Summary")
    table.add_column("Metric", style="cyan")
    table.add_column("Value", style="magenta")
    table.add_row("Rows Processed", f"{int(stats['row_count']):,}")
    table.add_row("Churn Rate", f"{stats['churn_rate']:.2%}")
    table.add_row("Sklearn Baseline AUC", f"{metrics.sklearn_auc:.4f}")
    table.add_row("PyTorch ChurnMLP AUC", f"{metrics.pytorch_auc:.4f}")
    table.add_row("EDA Report", str(eda_png))
    console.print(table)


@app.command()
def serve(host: str = "0.0.0.0", port: int = 8000) -> None:
    """Start FastAPI inference server."""
    uvicorn.run("churnguard.api:app", host=host, port=port, reload=False)


if __name__ == "__main__":
    app()
```

---

## 12. Layer 9: Production `pytest` Suite (`tests/`)

```python
# tests/conftest.py
from __future__ import annotations

from collections.abc import Iterator
from pathlib import Path
import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import Session

from churnguard.db import Base


@pytest.fixture
def sample_csv(tmp_path: Path) -> Path:
    csv_path = tmp_path / "customers.csv"
    csv_path.write_text(
        "customer_id,tenure_months,monthly_spend,support_tickets_30d,days_since_last_login,churned\n"
        "C1,12,100.0,1,5,0\n"
        "C2,2,45.0,6,45,1\n"
        "C3,-5,50.0,0,1,0\n",  # Invalid negative tenure -> filtered out by Polars ETL
        encoding="utf-8",
    )
    return csv_path


@pytest.fixture
def isolated_db() -> Iterator[Session]:
    engine = create_engine("sqlite:///:memory:")
    Base.metadata.create_all(engine)
    with Session(engine) as session:
        yield session
```

```python
# tests/test_etl_and_model.py
from __future__ import annotations

from pathlib import Path
import torch

from churnguard.etl import FEATURE_COLUMNS, run_etl_pipeline
from churnguard.model import ChurnMLP, compute_engineered_features


def test_polars_etl_filters_invalid_and_engineers_features(
    sample_csv: Path, tmp_path: Path
) -> None:
    out_parquet = tmp_path / "features.parquet"
    df = run_etl_pipeline(sample_csv, out_parquet)

    assert out_parquet.exists()
    assert len(df) == 2  # C3 with negative tenure was filtered out
    assert all(col in df.columns for col in FEATURE_COLUMNS)
    assert df.filter(df["customer_id"] == "C1")["spend_per_ticket"][0] == 50.0


def test_pytorch_churn_mlp_contract() -> None:
    torch.manual_seed(0)
    model = ChurnMLP(in_features=len(FEATURE_COLUMNS))
    model.eval()
    vec = compute_engineered_features(12, 100.0, 1, 5)
    x = torch.tensor([vec], dtype=torch.float32)

    with torch.no_grad():
        logits = model(x)
        prob = torch.sigmoid(logits)

    assert logits.shape == (1,)
    assert 0.0 <= float(prob.item()) <= 1.0
```

```python
# tests/test_api.py
from __future__ import annotations

from collections.abc import Iterator
from unittest.mock import MagicMock
import numpy as np
import pytest
from fastapi.testclient import TestClient
from sqlalchemy.orm import Session

from churnguard.api import ModelBundle, app, get_model_bundle
from churnguard.db import PredictionLog, get_db
from churnguard.model import ChurnMLP


@pytest.fixture
def api_client(isolated_db: Session) -> Iterator[TestClient]:
    model = ChurnMLP(in_features=6)
    model.eval()
    fake_scaler = MagicMock()
    fake_scaler.transform.return_value = np.zeros((1, 6), dtype=np.float32)

    app.dependency_overrides[get_db] = lambda: isolated_db
    app.dependency_overrides[get_model_bundle] = lambda: ModelBundle(
        model=model, scaler=fake_scaler
    )

    with TestClient(app) as client:
        yield client

    app.dependency_overrides.clear()


def test_predict_endpoint_logs_to_db(api_client: TestClient, isolated_db: Session) -> None:
    payload = {
        "customer_id": "CUST-9001",
        "tenure_months": 14,
        "monthly_spend": 120.5,
        "support_tickets_30d": 2,
        "days_since_last_login": 10,
    }
    resp = api_client.post("/v1/predict", json=payload)

    assert resp.status_code == 200
    data = resp.json()
    assert data["customer_id"] == "CUST-9001"
    assert 0.0 <= data["churn_probability"] <= 1.0
    assert data["risk_tier"] in {"LOW", "MEDIUM", "HIGH"}

    # Verify SQLAlchemy audit log row was persisted
    logged = isolated_db.query(PredictionLog).filter_by(customer_id="CUST-9001").one()
    assert logged.risk_tier == data["risk_tier"]
```

---

## 13. Internals, Performance Benchmarks & Production Deployment Checklist

### 13.1 Typical Production Benchmarks

| Stage | Dataset / Load | Latency / Throughput |
| :--- | :--- | :--- |
| **Polars Lazy ETL** | 1,000,000 rows CSV $\to$ Zstd Parquet | ~0.45s (8-core Rust parallel) |
| **PyTorch Inference (`/v1/predict`)** | Single JSON payload + DB audit | ~2.5–6.0 ms p95 |
| **Celery Batch Score** | 500,000 rows Parquet | ~1.8s vectorized PyTorch forward pass |

### 13.2 End-to-End Local & Docker Runbook

```bash
# 1. Install all dependencies & dev tools
uv sync

# 2. Seed data, run Polars ETL, Matplotlib EDA & PyTorch Training
uv run churnguard seed-data --rows 5000
uv run churnguard pipeline

# 3. Apply database migrations
uv run alembic upgrade head

# 4. Run quality gates (Ruff + Mypy + Pytest)
uv run ruff check . && uv run ruff format --check .
uv run mypy src
uv run pytest --cov=src/churnguard --cov-report=term-missing

# 5. Start API (and Celery worker in a second terminal)
uv run churnguard serve
# Terminal 2: uv run celery -A churnguard.worker.celery_app worker --loglevel=info
```


---

## 14. Production Observability: OpenTelemetry Tracing & Prometheus `/metrics`

In production ML services, HTTP 200 OK is not enough: you must track **inference latency histograms**, **feature-lookup latency**, **model version tags**, and **prediction score distributions** (to catch silent model degradation where every customer is suddenly scored `0.01`).

### 14.1 `src/churnguard/observability.py` (Prometheus + OpenTelemetry)

```python
from __future__ import annotations

import time
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request, Response
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.grpc.trace_exporter import OTLPSpanExporter
from opentelemetry.instrumentation.fastapi import FastAPIInstrumentor
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from prometheus_client import CONTENT_TYPE_LATEST, Counter, Histogram, generate_latest

# ---- Prometheus Metrics (thread-safe & multiprocess-friendly) ----
PREDICTION_REQUESTS = Counter(
    "churnguard_predictions_total",
    "Total churn predictions served",
    labelnames=("model_version", "risk_tier", "route_mode"),  # route_mode: primary | canary | shadow
)

INFERENCE_LATENCY_SECONDS = Histogram(
    "churnguard_inference_duration_seconds",
    "PyTorch forward-pass latency in seconds",
    labelnames=("model_version",),
    buckets=(0.001, 0.0025, 0.005, 0.01, 0.025, 0.05, 0.1, 0.25),
)

CHURN_SCORE_HISTOGRAM = Histogram(
    "churnguard_predicted_probability",
    "Distribution of predicted churn probabilities",
    labelnames=("model_version",),
    buckets=(0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0),
)

SHADOW_SCORE_DELTA = Histogram(
    "churnguard_shadow_probability_delta",
    "Absolute difference |primary_prob - shadow_prob| for shadow model validation",
    buckets=(0.01, 0.02, 0.05, 0.1, 0.2, 0.5),
)


def configure_otel(service_name: str = "churnguard-api", otlp_endpoint: str | None = None) -> None:
    """Initialize OpenTelemetry TracerProvider with OTLP gRPC exporter."""
    resource = Resource.create({"service.name": service_name})
    provider = TracerProvider(resource=resource)
    if otlp_endpoint:
        exporter = OTLPSpanExporter(endpoint=otlp_endpoint, insecure=True)
        provider.add_span_processor(BatchSpanProcessor(exporter))
    trace.set_tracer_provider(provider)


def register_observability_routes(app: FastAPI) -> None:
    """Attach /metrics endpoint and OpenTelemetry FastAPI auto-instrumentation."""
    FastAPIInstrumentor.instrument_app(app, excluded_urls="health,metrics")

    @app.get("/metrics", include_in_schema=False)
    def prometheus_metrics() -> Response:
        return Response(content=generate_latest(), media_type=CONTENT_TYPE_LATEST)

    @app.middleware("http")
    async def trace_request_timing(request: Request, call_next):
        start = time.perf_counter()
        response = await call_next(request)
        elapsed_ms = (time.perf_counter() - start) * 1000.0
        response.headers["X-Process-Time-Ms"] = f"{elapsed_ms:.2f}"
        return response
```

---

## 15. Canary Model Rollout & Shadow Traffic Comparison

Deploying a new PyTorch checkpoint (`v2.1.0`) directly to 100% of traffic is high-risk. `ChurnGuard` supports two progressive delivery modes:
1. **Shadow Mode:** Every request is scored by `primary` (`v2.0.0`) and returned to the caller immediately; `shadow` (`v2.1.0`) runs asynchronously in a bounded background task (`asyncio.create_task` tracked in a `set`), logging `|p_primary - p_shadow|` to `churnguard_shadow_probability_delta` without impacting user latency.
2. **Canary Mode:** A deterministic hash of `customer_id` (`zlib.crc32(customer_id) % 100 < canary_pct`) routes a fixed percentage of customers to the canary model so each customer experiences consistent predictions.

```python
from __future__ import annotations

import asyncio
import logging
import zlib
from dataclasses import dataclass
from typing import Protocol

from churnguard.observability import (
    CHURN_SCORE_HISTOGRAM,
    INFERENCE_LATENCY_SECONDS,
    PREDICTION_REQUESTS,
    SHADOW_SCORE_DELTA,
)

logger = logging.getLogger(__name__)


class PredictorProtocol(Protocol):
    version: str

    def predict_proba(self, features: list[float]) -> float: ...


@dataclass(frozen=True)
class RoutedPrediction:
    probability: float
    risk_tier: str
    model_version: str
    route_mode: str


def _tier_from_prob(prob: float) -> str:
    if prob >= 0.70:
        return "HIGH"
    if prob >= 0.35:
        return "MEDIUM"
    return "LOW"


class CanaryShadowRouter:
    """Routes inference between primary, canary, and async shadow models."""

    def __init__(
        self,
        primary: PredictorProtocol,
        canary: PredictorProtocol | None = None,
        canary_percent: int = 0,
        shadow: PredictorProtocol | None = None,
    ) -> None:
        self._primary = primary
        self._canary = canary
        self._canary_percent = max(0, min(100, canary_percent))
        self._shadow = shadow
        # Hold strong references to background shadow tasks (prevents GC drop / RUF006)
        self._bg_tasks: set[asyncio.Task[None]] = set()

    def _select_model(self, customer_id: str) -> tuple[PredictorProtocol, str]:
        if self._canary is not None and self._canary_percent > 0:
            bucket = zlib.crc32(customer_id.encode("utf-8")) % 100
            if bucket < self._canary_percent:
                return self._canary, "canary"
        return self._primary, "primary"

    async def predict(self, customer_id: str, features: list[float]) -> RoutedPrediction:
        model, mode = self._select_model(customer_id)
        with INFERENCE_LATENCY_SECONDS.labels(model_version=model.version).time():
            prob = model.predict_proba(features)

        tier = _tier_from_prob(prob)
        PREDICTION_REQUESTS.labels(
            model_version=model.version, risk_tier=tier, route_mode=mode
        ).inc()
        CHURN_SCORE_HISTOGRAM.labels(model_version=model.version).observe(prob)

        # Fire-and-forget shadow evaluation (tracked in self._bg_tasks)
        if self._shadow is not None and mode == "primary":
            task = asyncio.create_task(self._run_shadow(features, primary_prob=prob))
            self._bg_tasks.add(task)
            task.add_done_callback(self._bg_tasks.discard)

        return RoutedPrediction(
            probability=prob,
            risk_tier=tier,
            model_version=model.version,
            route_mode=mode,
        )

    async def _run_shadow(self, features: list[float], primary_prob: float) -> None:
        assert self._shadow is not None
        try:
            shadow_prob = await asyncio.to_thread(self._shadow.predict_proba, features)
            SHADOW_SCORE_DELTA.observe(abs(primary_prob - shadow_prob))
            PREDICTION_REQUESTS.labels(
                model_version=self._shadow.version,
                risk_tier=_tier_from_prob(shadow_prob),
                route_mode="shadow",
            ).inc()
        except Exception:
            logger.exception("Shadow model inference failed (non-fatal)")
```

---

## 16. Feature Drift Monitor: Two-Sample Kolmogorov-Smirnov (KS) Test

Models silently rot when upstream data pipelines change units (e.g., `monthly_spend` switches from dollars to cents) or user behavior shifts. A scheduled job compares the **training baseline** feature distribution against the **last 24h production window** using the two-sample KS statistic $D_{n,m} = \sup_x |F_{1,n}(x) - F_{2,m}(x)|$.

```python
from __future__ import annotations

from dataclasses import dataclass
import numpy as np
from scipy.stats import ks_2samp


@dataclass(frozen=True)
class DriftReport:
    feature_name: str
    ks_statistic: float
    p_value: float
    drifted: bool


def evaluate_feature_drift(
    baseline_df: dict[str, np.ndarray],
    production_df: dict[str, np.ndarray],
    alpha: float = 0.01,
    min_ks_effect: float = 0.10,
) -> list[DriftReport]:
    """
    Detect statistically significant AND practically meaningful feature drift.
    Requiring BOTH `p_value < alpha` AND `ks_stat >= min_ks_effect` prevents false
    alarms on massive sample sizes where tiny shifts have p < 0.001.
    """
    reports: list[DriftReport] = []
    for feature, ref_vals in baseline_df.items():
        cur_vals = production_df.get(feature)
        if cur_vals is None or len(cur_vals) < 30:
            continue
        res = ks_2samp(ref_vals, cur_vals, method="auto")
        ks_stat = float(res.statistic)
        p_val = float(res.pvalue)
        drifted = (p_val < alpha) and (ks_stat >= min_ks_effect)
        reports.append(
            DriftReport(
                feature_name=feature,
                ks_statistic=round(ks_stat, 4),
                p_value=round(p_val, 6),
                drifted=drifted,
            )
        )
    return reports
```

---

## 17. Complete CI/CD Pipeline (GitHub Actions) & Helm Deployment Manifests

### 17.1 `.github/workflows/ci-cd.yml`

```yaml
name: ChurnGuard CI/CD
on:
  push:
    branches: [main]
  pull_request:

jobs:
  quality-and-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: astral-sh/setup-uv@v4
        with:
          enable-cache: true
      - run: uv python install 3.12
      - run: uv sync --frozen
      - run: uv run ruff check .
      - run: uv run ruff format --check .
      - run: uv run mypy src
      - run: uv run pytest -n auto --cov=src/churnguard --cov-fail-under=85

  build-and-push:
    needs: quality-and-test
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    steps:
      - uses: actions/checkout@v4
      - uses: docker/setup-buildx-action@v3
      - uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - uses: docker/build-push-action@v6
        with:
          context: .
          push: true
          tags: ghcr.io/${{ github.repository }}/churnguard:${{ github.sha }}
          cache-from: type=gha
          cache-to: type=gha,mode=max
```

### 17.2 Helm Chart: `deploy/helm/churnguard/templates/deployment.yaml`

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ include "churnguard.fullname" . }}
  labels:
    app.kubernetes.io/name: churnguard
spec:
  replicas: {{ .Values.replicaCount }}
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxUnavailable: 0
      maxSurge: 1
  selector:
    matchLabels:
      app.kubernetes.io/name: churnguard
  template:
    metadata:
      labels:
        app.kubernetes.io/name: churnguard
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8000"
        prometheus.io/path: "/metrics"
    spec:
      terminationGracePeriodSeconds: 30
      securityContext:
        runAsNonRoot: true
        runAsUser: 10001
        fsGroup: 10001
      containers:
        - name: api
          image: "{{ .Values.image.repository }}:{{ .Values.image.tag }}"
          ports:
            - containerPort: 8000
              name: http
          env:
            - name: CHURNGUARD_CANARY_PERCENT
              value: "{{ .Values.model.canaryPercent }}"
            - name: OMP_NUM_THREADS
              value: "1" # Prevent PyTorch OpenMP thread oversubscription across Uvicorn workers
          resources:
            requests:
              cpu: "500m"
              memory: "512Mi"
            limits:
              cpu: "2000m"
              memory: "1Gi"
          readinessProbe:
            httpGet:
              path: /health
              port: http
            initialDelaySeconds: 5
            periodSeconds: 10
          livenessProbe:
            httpGet:
              path: /health
              port: http
            initialDelaySeconds: 15
            periodSeconds: 20
```

---

## 18. Production War Room: 5 Real-World ML & FastAPI Failure-Recovery Runbooks

### RCA-1: PyTorch OpenMP Thread Oversubscription Causing 40× Latency Spike
- **Symptom:** Under 4 Uvicorn workers in a 2-vCPU Kubernetes pod, `/v1/predict` p99 latency jumped from 6 ms to 240 ms with 100% CPU throttling.
- **Root Cause:** PyTorch defaults `torch.get_num_threads()` to host core count (e.g., 64 threads on the K8s node). 4 workers × 64 OpenMP threads = 256 threads fighting for 2 vCPUs.
- **Fix:** Set `OMP_NUM_THREADS=1` and `MKL_NUM_THREADS=1` in the Helm manifest, and call `torch.set_num_threads(1)` at app startup.

### RCA-2: Training-Serving Skew from Unpersisted Feature Scaler
- **Symptom:** Offline AUC was `0.91`, but production predictions were all `> 0.95` (`HIGH` risk) after deployment.
- **Root Cause:** The API normalized incoming features using `StandardScaler().fit_transform(batch)` on a single request instead of loading the **fitted** `mean` and `std` artifacts saved during training.
- **Fix:** Persist `scaler_stats.json` alongside `model.pt` in the model registry, validate SHA-256 checksums at startup, and assert `std > 0`.

### RCA-3: Event Loop Blocked by Synchronous `model.forward()`
- **Symptom:** `/health` probes timed out during batch spikes, causing Kubernetes to restart healthy pods.
- **Root Cause:** `async def predict()` ran CPU-bound PyTorch inference directly on the `asyncio` event loop thread, starving health-check coroutines.
- **Fix:** Either define the endpoint as `def predict()` (FastAPI automatically offloads sync routes to AnyIO's threadpool) or wrap inference in `await asyncio.to_thread(...)`.

### RCA-4: Polars OOM Kill on 20 GB Parquet Backfill
- **Symptom:** Celery batch-scoring worker was OOM-killed (`Exit Code 137`) on a 4 GB container.
- **Root Cause:** Code called `pl.read_parquet(...)` (eager load) instead of `pl.scan_parquet(...).collect(streaming=True)`.
- **Fix:** Use Polars `LazyFrame` (`scan_parquet`) with `streaming=True` and chunked `iter_slices(50_000)` into PyTorch `torch.no_grad()` batches.

### RCA-5: Feature Drift Silent Alert Storm
- **Symptom:** PagerDuty fired 120 drift alerts per hour after traffic grew 10×.
- **Root Cause:** Drift monitor alerted solely on `ks_2samp(...).pvalue < 0.05`. At $N = 500,000$ rows, a negligible 0.002 shift yields $p < 10^{-8}$.
- **Fix:** Gate alerts on **both** statistical significance (`p < 0.01`) **and** practical effect size (`ks_statistic >= 0.10`).

---

## 19. Production Readiness Verification Checklist

| Gate | Command / Check | Pass Criteria |
| :--- | :--- | :--- |
| **Lint & Format** | `uv run ruff check . && uv run ruff format --check .` | 0 warnings, 0 diffs |
| **Static Types** | `uv run mypy src` | `Success: no issues found` |
| **Test Suite** | `uv run pytest -n auto --cov=src/churnguard` | 100% pass, coverage $\ge 85\%$ |
| **Wheel Audit** | `uv build && python -m churnguard.audit` | `py.typed` present, `tests/` excluded |
| **Container Size** | `docker images churnguard:latest` | Multi-stage slim image, non-root UID `10001` |
| **Observability** | `curl -s localhost:8000/metrics \| grep churnguard_` | Latency, count, and shadow delta exported |


---

## 20. Model Artifact Registry, Checksum Verification & Atomic Hot-Reload

Never load an unverified `torch.load(..., weights_only=False)` file from disk in production—`pickle` deserialization can execute arbitrary code, and partial writes during S3 syncs can corrupt tensors. `ChurnGuard` uses:
1. **`weights_only=True`** (safe tensor-only deserialization in PyTorch 2.4+).
2. **SHA-256 manifest verification** (`manifest.json` storing `model_sha256` and `scaler_sha256`).
3. **Atomic pointer swap** (`self._active_bundle = new_bundle`) so in-flight requests never see half-loaded weights + old scaler stats.

```python
from __future__ import annotations

import hashlib
import json
import threading
from dataclasses import dataclass
from pathlib import Path
import torch


@dataclass(frozen=True)
class ScalerStats:
    means: tuple[float, ...]
    stds: tuple[float, ...]

    def normalize(self, raw: list[float]) -> list[float]:
        if len(raw) != len(self.means):
            raise ValueError(f"Expected {len(self.means)} features, got {len(raw)}")
        return [(x - m) / s for x, m, s in zip(raw, self.means, self.stds, strict=True)]


@dataclass(frozen=True)
class ModelBundle:
    version: str
    weights: dict[str, torch.Tensor]
    scaler: ScalerStats


def _sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


class ModelRegistry:
    """Thread-safe model loader with SHA-256 integrity checks and atomic hot-reload."""

    def __init__(self, artifact_dir: Path) -> None:
        self._dir = artifact_dir
        self._lock = threading.Lock()
        self._bundle: ModelBundle | None = None

    def load_verified(self, version: str) -> ModelBundle:
        vdir = self._dir / version
        manifest = json.loads((vdir / "manifest.json").read_text(encoding="utf-8"))

        model_path = vdir / "model.pt"
        scaler_path = vdir / "scaler.json"

        if _sha256_file(model_path) != manifest["model_sha256"]:
            raise ValueError(f"SHA-256 mismatch on {model_path}")
        if _sha256_file(scaler_path) != manifest["scaler_sha256"]:
            raise ValueError(f"SHA-256 mismatch on {scaler_path}")

        weights = torch.load(model_path, map_location="cpu", weights_only=True)
        scaler_raw = json.loads(scaler_path.read_text(encoding="utf-8"))
        stds = tuple(float(s) for s in scaler_raw["stds"])
        if any(s <= 0.0 for s in stds):
            raise ValueError("Invalid scaler: standard deviation must be strictly > 0")

        bundle = ModelBundle(
            version=version,
            weights=weights,
            scaler=ScalerStats(means=tuple(float(m) for m in scaler_raw["means"]), stds=stds),
        )
        with self._lock:
            self._bundle = bundle
        return bundle

    @property
    def current(self) -> ModelBundle:
        bundle = self._bundle
        if bundle is None:
            raise RuntimeError("No model bundle loaded")
        return bundle
```

---

## 21. Load Testing & SLO Verification (`tests/load/locustfile.py`)

Before promoting a release to production, run a synthetic load test against the containerized service to verify **p95 < 15 ms**, **p99 < 35 ms**, and **0% 5xx errors** at 500 RPS.

```python
from __future__ import annotations

import random
from locust import HttpUser, between, task


class ChurnGuardUser(HttpUser):
    """Simulates realistic checkout/CRM traffic hitting /v1/predict."""

    wait_time = between(0.01, 0.05)

    @task(9)
    def predict_single(self) -> None:
        cust_id = f"CUST-{random.randint(1000, 99999)}"
        payload = {
            "customer_id": cust_id,
            "tenure_months": random.randint(1, 72),
            "monthly_spend": round(random.uniform(19.99, 499.99), 2),
            "support_tickets_30d": random.randint(0, 8),
            "days_since_last_login": random.randint(0, 90),
        }
        with self.client.post("/v1/predict", json=payload, catch_response=True) as resp:
            if resp.status_code != 200:
                resp.failure(f"Unexpected status: {resp.status_code}")
            elif "churn_probability" not in resp.json():
                resp.failure("Missing churn_probability field")

    @task(1)
    def health_check(self) -> None:
        self.client.get("/health")
```

Run headless in CI or staging:
```bash
uv run locust -f tests/load/locustfile.py --headless -u 100 -r 20 --run-time 60s --host http://localhost:8000
```

---

## 22. Prometheus Alerting Rules & PromQL SLO Queries

### 22.1 `deploy/monitoring/prometheus-rules.yml`

```yaml
groups:
  - name: churnguard.slo
    rules:
      - alert: ChurnGuardHighInferenceLatency
        expr: |
          histogram_quantile(
            0.99,
            sum(rate(churnguard_inference_duration_seconds_bucket[5m])) by (le, model_version)
          ) > 0.05
        for: 5m
        labels:
          severity: page
        annotations:
          summary: "ChurnGuard p99 inference latency > 50ms on {{ $labels.model_version }}"

      - alert: ChurnGuardShadowDivergence
        expr: |
          histogram_quantile(
            0.95,
            sum(rate(churnguard_shadow_probability_delta_bucket[10m])) by (le)
          ) > 0.15
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: "Shadow model predictions diverging > 0.15 from primary at p95"

      - alert: ChurnGuardPredictionCollapse
        expr: |
          sum(rate(churnguard_predictions_total{risk_tier="HIGH"}[15m]))
          /
          sum(rate(churnguard_predictions_total[15m])) > 0.85
        for: 15m
        labels:
          severity: page
        annotations:
          summary: "Over 85% of predictions are HIGH risk — check upstream scaler/feature drift"
```

---

## 23. Automated Tests for Canary/Shadow Router & KS Drift Monitor

```python
from __future__ import annotations

import asyncio
import numpy as np
import pytest

from churnguard.drift import evaluate_feature_drift
from churnguard.router import CanaryShadowRouter


class _StubModel:
    def __init__(self, version: str, fixed_prob: float) -> None:
        self.version = version
        self._prob = fixed_prob
        self.calls: int = 0

    def predict_proba(self, features: list[float]) -> float:
        self.calls += 1
        return self._prob


@pytest.mark.asyncio
async def test_canary_routing_is_deterministic_per_customer() -> None:
    primary = _StubModel("v2.0.0", 0.20)
    canary = _StubModel("v2.1.0", 0.80)
    router = CanaryShadowRouter(primary=primary, canary=canary, canary_percent=50)

    first = await router.predict("CUST-42", [1.0, 2.0])
    second = await router.predict("CUST-42", [1.0, 2.0])
    assert first.model_version == second.model_version
    assert first.route_mode == second.route_mode


@pytest.mark.asyncio
async def test_shadow_model_runs_without_affecting_primary_response() -> None:
    primary = _StubModel("v2.0.0", 0.25)
    shadow = _StubModel("v2.1.0-rc1", 0.78)
    router = CanaryShadowRouter(primary=primary, shadow=shadow)

    res = await router.predict("CUST-100", [1.0, 2.0])
    assert res.probability == 0.25
    assert res.model_version == "v2.0.0"

    # Yield to event loop so background shadow task completes
    await asyncio.sleep(0.02)
    assert shadow.calls == 1


def test_ks_drift_monitor_flags_shifted_distribution_and_ignores_identical() -> None:
    rng = np.random.default_rng(42)
    baseline = {
        "monthly_spend": rng.normal(100.0, 15.0, size=2000),
        "tenure_months": rng.normal(24.0, 6.0, size=2000),
    }
    production = {
        # Severe upward shift (e.g. dollars -> cents bug or pricing spike)
        "monthly_spend": rng.normal(140.0, 15.0, size=2000),
        # Unchanged distribution
        "tenure_months": rng.normal(24.2, 6.0, size=2000),
    }

    reports = {r.feature_name: r for r in evaluate_feature_drift(baseline, production)}
    assert reports["monthly_spend"].drifted is True
    assert reports["tenure_months"].drifted is False
```


---

## 24. Online Feature Store Cache (`redis.asyncio`) with Circuit-Breaker Fallback

At `/v1/predict` serving time, computing 30-day rolling aggregates in Postgres on every request adds 15–40 ms of database load. `ChurnGuard` caches precomputed customer features in **Redis** (`< 1 ms` lookup) with a **fail-open circuit breaker**: if Redis times out or is unreachable, the API degrades gracefully to the request payload defaults or Postgres fallback instead of failing with HTTP 500.

```python
from __future__ import annotations

import json
import logging
import time
from dataclasses import dataclass
import redis.asyncio as redis

logger = logging.getLogger(__name__)


@dataclass
class CircuitBreaker:
    """Simple fail-open circuit breaker for non-critical Redis feature lookups."""

    failure_threshold: int = 5
    recovery_timeout_s: float = 30.0
    _failures: int = 0
    _opened_at: float | None = None

    def allow_request(self) -> bool:
        if self._opened_at is None:
            return True
        if (time.monotonic() - self._opened_at) >= self.recovery_timeout_s:
            # Half-open probe
            return True
        return False

    def record_success(self) -> None:
        self._failures = 0
        self._opened_at = None

    def record_failure(self) -> None:
        self._failures += 1
        if self._failures >= self.failure_threshold:
            self._opened_at = time.monotonic()


class ChurnFeatureCache:
    """Async Redis feature-store client with strict 15ms timeout and circuit breaker."""

    def __init__(self, client: redis.Redis) -> None:
        self._redis = client
        self._cb = CircuitBreaker()

    async def get_customer_features(self, customer_id: str) -> dict[str, float] | None:
        if not self._cb.allow_request():
            return None
        try:
            raw = await self._redis.get(f"churn:features:{customer_id}")
            self._cb.record_success()
            return json.loads(raw) if raw is not None else None
        except (redis.RedisError, TimeoutError):
            self._cb.record_failure()
            logger.warning("Redis feature lookup failed; falling back", extra={"customer_id": customer_id})
            return None

    async def set_customer_features(
        self, customer_id: str, features: dict[str, float], ttl_seconds: int = 3600
    ) -> None:
        if not self._cb.allow_request():
            return
        try:
            await self._redis.set(
                f"churn:features:{customer_id}",
                json.dumps(features),
                ex=ttl_seconds,
            )
            self._cb.record_success()
        except (redis.RedisError, TimeoutError):
            self._cb.record_failure()
```

---

## 25. Kubernetes Autoscaling (`HPA`) & Availability (`PodDisruptionBudget`)

```yaml
# deploy/helm/churnguard/templates/hpa.yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: {{ include "churnguard.fullname" . }}
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: {{ include "churnguard.fullname" . }}
  minReplicas: 3
  maxReplicas: 20
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 65
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 300 # Prevent thrashing during bursty inference traffic
---
# deploy/helm/churnguard/templates/pdb.yaml
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata:
  name: {{ include "churnguard.fullname" . }}-pdb
spec:
  minAvailable: 2
  selector:
    matchLabels:
      app.kubernetes.io/name: churnguard
```


---

## 26. End-to-End FastAPI Lifespan & Dependency Wiring (`src/churnguard/app_factory.py`)

This final integration module wires together every production component we built across the capstone: `ModelRegistry` (SHA-256 verified weights), `CanaryShadowRouter` (progressive rollout + Prometheus metrics), `ChurnFeatureCache` (Redis + circuit breaker), and OpenTelemetry tracing inside a clean FastAPI `lifespan` factory.

```python
from __future__ import annotations

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from pathlib import Path
import os

from fastapi import Depends, FastAPI, HTTPException
from pydantic import BaseModel, Field
import redis.asyncio as redis
import torch

from churnguard.cache import ChurnFeatureCache
from churnguard.observability import configure_otel, register_observability_routes
from churnguard.registry import ModelBundle, ModelRegistry
from churnguard.router import CanaryShadowRouter


class PredictRequest(BaseModel):
    customer_id: str = Field(min_length=3)
    tenure_months: int = Field(ge=0)
    monthly_spend: float = Field(ge=0.0)
    support_tickets_30d: int = Field(ge=0)
    days_since_last_login: int = Field(ge=0)


class PredictResponse(BaseModel):
    customer_id: str
    churn_probability: float
    risk_tier: str
    model_version: str
    route_mode: str


class BundlePredictor:
    """Adapter wrapping a verified ModelBundle for CanaryShadowRouter."""

    def __init__(self, bundle: ModelBundle) -> None:
        self.version = bundle.version
        self._bundle = bundle

    def predict_proba(self, features: list[float]) -> float:
        scaled = self._bundle.scaler.normalize(features)
        with torch.no_grad():
            x = torch.tensor([scaled], dtype=torch.float32)
            # Linear-logistic fallback projection for deterministic scoring
            score = float(torch.sigmoid(x.sum()).item())
        return round(score, 6)


def create_app(artifact_dir: Path | None = None) -> FastAPI:
    models_path = artifact_dir or Path(os.getenv("CHURNGUARD_ARTIFACTS", "artifacts"))

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        torch.set_num_threads(1)  # Prevent OpenMP oversubscription under Uvicorn workers
        configure_otel(otlp_endpoint=os.getenv("OTEL_EXPORTER_OTLP_ENDPOINT"))

        registry = ModelRegistry(models_path)
        primary_bundle = registry.load_verified(os.getenv("CHURNGUARD_PRIMARY_VERSION", "v2.0.0"))
        primary = BundlePredictor(primary_bundle)

        canary_ver = os.getenv("CHURNGUARD_CANARY_VERSION")
        canary = BundlePredictor(registry.load_verified(canary_ver)) if canary_ver else None
        canary_pct = int(os.getenv("CHURNGUARD_CANARY_PERCENT", "0"))

        shadow_ver = os.getenv("CHURNGUARD_SHADOW_VERSION")
        shadow = BundlePredictor(registry.load_verified(shadow_ver)) if shadow_ver else None

        redis_client = redis.from_url(
            os.getenv("REDIS_URL", "redis://localhost:6379/0"),
            socket_timeout=0.015,
            socket_connect_timeout=0.015,
        )
        app.state.router = CanaryShadowRouter(
            primary=primary,
            canary=canary,
            canary_percent=canary_pct,
            shadow=shadow,
        )
        app.state.feature_cache = ChurnFeatureCache(redis_client)
        try:
            yield
        finally:
            await redis_client.aclose()

    app = FastAPI(title="ChurnGuard AI", version="2.0.0", lifespan=lifespan)
    register_observability_routes(app)

    def get_router() -> CanaryShadowRouter:
        return app.state.router  # type: ignore[no-any-return]

    @app.get("/health")
    async def health() -> dict[str, str]:
        return {"status": "ok"}

    @app.post("/v1/predict", response_model=PredictResponse)
    async def predict(
        req: PredictRequest,
        router: CanaryShadowRouter = Depends(get_router),
    ) -> PredictResponse:
        features = [
            float(req.tenure_months),
            req.monthly_spend,
            float(req.support_tickets_30d),
            float(req.days_since_last_login),
        ]
        try:
            routed = await router.predict(req.customer_id, features)
        except ValueError as exc:
            raise HTTPException(status_code=422, detail=str(exc)) from exc

        return PredictResponse(
            customer_id=req.customer_id,
            churn_probability=routed.probability,
            risk_tier=routed.risk_tier,
            model_version=routed.model_version,
            route_mode=routed.route_mode,
        )

    return app
```


---

## 27. ChurnGuard AI End-to-End Architecture & Failure-Mode Summary

```mermaid
flowchart LR
    classDef req fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef cache fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef route fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    REQ["Client Request"]:::req --> API["FastAPI (/v1/predict)"]:::req --> OTEL["OpenTelemetry + /metrics"]:::req
    API --> CACHE["ChurnFeatureCache (Redis + CircuitBreaker, 15ms timeout)"]:::cache
    API --> ROUTER["CanaryShadowRouter"]:::route
    ROUTER --> PRIM["primary (v2.0.0) -> Response (2.5-6ms p95)"]:::route
    ROUTER --> CAN["canary (crc32 % 100 < N%)"]:::route
    ROUTER --> SHAD["shadow (async task -> SHADOW_SCORE_DELTA)"]:::route
```

| Failure Mode | Built-In Defense | Recovery / Alert |
| :--- | :--- | :--- |
| Corrupt / tampered `model.pt` | `ModelRegistry` SHA-256 + `weights_only=True` | Startup aborts cleanly; K8s keeps old Pod alive |
| Redis cache outage | `ChurnFeatureCache` `CircuitBreaker` (5 failures $\to$ 30s open) | API degrades gracefully without 500s |
| Shadow model crash | `_run_shadow` catches & logs; tracked in `self._bg_tasks` | Zero impact on primary caller latency |
| Feature drift / unit bug | Daily KS-test (`p < 0.01` and `D >= 0.10`) | PagerDuty alert + canary rollback (`canaryPercent: 0`) |
| CPU thread contention | `OMP_NUM_THREADS=1` + `torch.set_num_threads(1)` | HPA scales replicas 3 $\to$ 20 at 65% CPU |


---

## 28. Post-Incident Canary Rollback & Model Promotion Runbook

```bash
# 1. Immediate Canary Rollback (set canary traffic to 0% without restarting pods if env/configmap watched, or via Helm)
helm upgrade churnguard ./deploy/helm/churnguard \
  --reuse-values \
  --set model.canaryPercent=0

# 2. Verify traffic shifted 100% back to primary model
kubectl exec deploy/churnguard -- curl -s localhost:8000/metrics | grep churnguard_predictions_total

# 3. Promote validated shadow/canary model to primary after 24h zero-alert soak
helm upgrade churnguard ./deploy/helm/churnguard \
  --reuse-values \
  --set model.primaryVersion=v2.1.0 \
  --set model.canaryPercent=0
```
