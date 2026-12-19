# Multi-stage production Dockerfile for docs_viewer
# Build from repository root:
#   docker build -f docs_viewer/Dockerfile -t docs-viewer:latest .
# Run:
#   docker run -p 8000:8000 docs-viewer:latest

FROM python:3.12-slim AS builder

WORKDIR /build

# Install uv for fast, deterministic dependency installation
RUN pip install --no-cache-dir uv

# Copy project metadata first to leverage Docker layer caching
COPY docs_viewer/pyproject.toml docs_viewer/README.md ./docs_viewer/
COPY docs_viewer/src ./docs_viewer/src

RUN uv venv /opt/venv \
    && uv pip install --python /opt/venv/bin/python --no-cache ./docs_viewer


FROM python:3.12-slim AS runtime

# Create non-root user for container security
RUN useradd --create-home --shell /bin/bash appuser

WORKDIR /app

# Copy pre-built virtual environment from builder stage
COPY --from=builder /opt/venv /opt/venv
ENV PATH="/opt/venv/bin:$PATH"

# Copy repository markdown documentation (or override via volume mount at /app/docs)
COPY . /app/docs

ENV DOCS_REPO_ROOT=/app/docs \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

USER appuser

EXPOSE 8000

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD python -c "import os, urllib.request; port = os.environ.get('PORT', '8000'); urllib.request.urlopen(f'http://127.0.0.1:{port}/api/health')" || exit 1

CMD ["sh", "-c", "uvicorn docs_viewer.main:app --host 0.0.0.0 --port ${PORT:-8000} --workers 2"]
