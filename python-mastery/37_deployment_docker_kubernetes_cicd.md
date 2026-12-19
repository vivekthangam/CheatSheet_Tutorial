| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ TensorFlow & Stdlib](36_tensorflow_keras_and_stdlib_tools.md) | [⚡ Docs Viewer](../docs_viewer/README.md) |
| :--- | :--- | :--- |

# 🚀 Module 37: Deploying Python & FastAPI Apps (Linux Servers, Docker, Kubernetes & CI/CD)

> **Java $\to$ Python Deployment Mental Model**: In Java, you compile to a fat `.jar` and run `java -jar app.jar` (embedded Tomcat/Netty). In Python, you package your code + dependencies in an isolated virtual environment (`.venv`) and run an **ASGI process manager** (`uvicorn` or `gunicorn -k uvicorn.workers.UvicornWorker`) behind a reverse proxy or inside a container.

---

## 1. Java vs Python Deployment & CI/CD Map

| Concern | Java (Spring Boot) | Python (FastAPI / `docs_viewer`) |
| :--- | :--- | :--- |
| **Runtime Artifact** | Fat `.jar` / `.war` | Python wheel (`.whl`) + `.venv` or Docker image |
| **App Server** | Embedded Tomcat / Netty / Undertow | `Uvicorn` / `Hypercorn` / `Gunicorn + UvicornWorker` |
| **Process Manager (VM)** | `systemd` service running `java -jar` | `systemd` service running `uvicorn` / `gunicorn` |
| **Reverse Proxy** | Nginx / HAProxy / ALB | Nginx / Caddy / Traefik / ALB |
| **Container Base** | `eclipse-temurin:21-jre-alpine` | `python:3.12-slim` (multi-stage with `uv`) |
| **Linter / Static Check** | Checkstyle / SpotBugs / `javac` | `ruff` + `mypy` / `pyright` |
| **Test & Coverage** | JUnit 5 + JaCoCo (`mvn test`) | `pytest` + `pytest-cov` |
| **CI/CD Orchestrator** | GitHub Actions / GitLab CI / Jenkins | GitHub Actions / GitLab CI / ArgoCD (GitOps) |

---

## 2. Deploying on a Linux Server / VM (`systemd` + Nginx)

On an Ubuntu/RHEL VM (AWS EC2, DigitalOcean, Azure VM), never run `uvicorn --reload` in production. Instead:
1. Run `uvicorn` (or `gunicorn -k uvicorn.workers.UvicornWorker`) as a managed **`systemd`** service.
2. Put **Nginx** in front on ports `80`/`443` to terminate TLS (Let's Encrypt) and buffer slow clients.

### 2.1 `systemd` Unit File (`/etc/systemd/system/docs-viewer.service`)
```ini
[Unit]
Description=FastAPI Docs Viewer Service
After=network.target

[Service]
User=www-data
Group=www-data
WorkingDirectory=/opt/CheatSheet_Tutorial/docs_viewer
Environment="DOCS_REPO_ROOT=/opt/CheatSheet_Tutorial"
Environment="PYTHONUNBUFFERED=1"
ExecStart=/opt/CheatSheet_Tutorial/docs_viewer/.venv/bin/uvicorn \
    docs_viewer.main:app \
    --host 127.0.0.1 \
    --port 8000 \
    --workers 4 \
    --proxy-headers
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
```

### 2.2 Nginx Reverse Proxy (`/etc/nginx/sites-available/docs-viewer`)
```nginx
server {
    listen 80;
    server_name docs.example.com;

    location / {
        proxy_pass http://127.0.0.1:8000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # WebSocket / SSE streaming support
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_buffering off;
    }
}
```

---

## 3. Deploying with Docker & Docker Compose

Using a **multi-stage Dockerfile** with `uv` keeps the final image small (~150–200 MB), avoids shipping build compilers, and runs as a **non-root user**.

The repository already includes a ready-to-use [Dockerfile](file:///d:/vikki/stash/cheatsheet/workspace/CheatSheet_Tutorial/docs_viewer/Dockerfile):
```bash
# Build from the repository root so both docs_viewer and all .md files are included
docker build -f docs_viewer/Dockerfile -t docs-viewer:1.0.0 .

# Run locally on port 8000
docker run -d --name docs-viewer -p 8000:8000 docs-viewer:1.0.0

# Or mount live local markdown files without rebuilding the image:
docker run -d -p 8000:8000 -v "${PWD}:/app/docs:ro" -e DOCS_REPO_ROOT=/app/docs docs-viewer:1.0.0
```

### `compose.yaml` (Local & Single-Node Production)
```yaml
services:
  docs-viewer:
    build:
      context: .
      dockerfile: docs_viewer/Dockerfile
    ports:
      - "8000:8000"
    environment:
      DOCS_REPO_ROOT: /app/docs
    healthcheck:
      test: ["CMD", "python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/api/health')"]
      interval: 30s
      timeout: 5s
      retries: 3
    restart: unless-stopped
```

---

## 4. Deploying on Kubernetes (K8s) & Helm

Yes — FastAPI apps are first-class citizens in Kubernetes! Because `docs_viewer` exposes `GET /api/health`, Kubernetes `readinessProbe` and `livenessProbe` work out of the box.

### 4.1 Kubernetes `Deployment`, `Service`, `Ingress` & `HPA`
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: docs-viewer
  labels:
    app: docs-viewer
spec:
  replicas: 2
  selector:
    matchLabels:
      app: docs-viewer
  template:
    metadata:
      labels:
        app: docs-viewer
    spec:
      securityContext:
        runAsNonRoot: true
        runAsUser: 1000
      containers:
        - name: docs-viewer
          image: ghcr.io/your-org/docs-viewer:1.0.0
          ports:
            - containerPort: 8000
          env:
            - name: DOCS_REPO_ROOT
              value: /app/docs
          resources:
            requests:
              cpu: "100m"
              memory: "128Mi"
            limits:
              cpu: "500m"
              memory: "512Mi"
          readinessProbe:
            httpGet:
              path: /api/health
              port: 8000
            initialDelaySeconds: 5
            periodSeconds: 10
          livenessProbe:
            httpGet:
              path: /api/health
              port: 8000
            initialDelaySeconds: 15
            periodSeconds: 20
---
apiVersion: v1
kind: Service
metadata:
  name: docs-viewer-svc
spec:
  selector:
    app: docs-viewer
  ports:
    - port: 80
      targetPort: 8000
  type: ClusterIP
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: docs-viewer-ingress
  annotations:
    cert-manager.io/cluster-issuer: letsencrypt-prod
spec:
  ingressClassName: nginx
  tls:
    - hosts:
        - docs.example.com
      secretName: docs-viewer-tls
  rules:
    - host: docs.example.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: docs-viewer-svc
                port:
                  number: 80
```

> **Tip for AI/ML & Data Services on K8s**: If you add heavy ML models (PyTorch/Transformers) later, increase `initialDelaySeconds` (or use a `startupProbe`), attach a PersistentVolumeClaim (`PVC`) or S3 init-container for model weights, and use NVIDIA GPU device plugin (`nvidia.com/gpu: 1`) on GPU node pools.

---

## 5. CI/CD Stack & GitHub Actions Pipeline

For Python + FastAPI + Docker/K8s, the modern industry-standard CI/CD pipeline runs:
1. **Lint & Format**: `ruff check` + `ruff format --check` (replaces Checkstyle/Spotless)
2. **Type Check**: `mypy` or `pyright`
3. **Unit & Integration Tests**: `pytest --cov` (replaces `mvn test` + JaCoCo)
4. **Container Build & Security Scan**: `docker/build-push-action` + **Trivy** vulnerability scan
5. **Deploy**:
   - **GitOps (Recommended for K8s)**: Update image tag in a Helm `values.yaml` repo $\to$ **ArgoCD** or **Flux** auto-syncs to Kubernetes.
   - **Direct Helm**: `helm upgrade --install docs-viewer ./chart --atomic --wait` (see [HELM_FIX_GUIDE.md](../cloud-infrastructure/HELM_FIX_GUIDE.md) for troubleshooting).
   - **PaaS Alternatives (Zero K8s Ops)**: **Render**, **Railway**, **Fly.io**, **AWS App Runner**, or **Google Cloud Run** (point directly to `docs_viewer/Dockerfile`).

### Complete `.github/workflows/docs-viewer-ci.yml`
```yaml
name: Docs Viewer CI/CD

on:
  push:
    branches: [main]
    paths: ["docs_viewer/**", "python-mastery/**", "**.md"]
  pull_request:
    branches: [main]

permissions:
  contents: read
  packages: write

jobs:
  test:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: docs_viewer
    steps:
      - uses: actions/checkout@v4
      - uses: astral-sh/setup-uv@v4
      - run: uv sync --all-extras
      - run: uv run ruff check src tests
      - run: uv run pytest -v

  build-and-push:
    needs: test
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - uses: docker/build-push-action@v6
        with:
          context: .
          file: docs_viewer/Dockerfile
          push: true
          tags: ghcr.io/${{ github.repository }}/docs-viewer:${{ github.sha }},ghcr.io/${{ github.repository }}/docs-viewer:latest
```


---

## 6. Linux Internals for Containers: cgroups v2, Namespaces, & `systemd`

To debug production container outages, you cannot treat Docker or Kubernetes as magic. A container is simply a regular Linux process isolated by **Namespaces** (what it can *see*) and constrained by **cgroups v2** (how much it can *use*).

### 6.1 Linux Namespaces & `cgroups v2` Deep Dive

| Kernel Mechanism | What It Isolates / Controls | Java / JVM Analogy | Common Production Failure Mode |
| :--- | :--- | :--- | :--- |
| **PID Namespace** | Process tree (`PID 1` inside container) | Separate OS process | `PID 1` ignores `SIGTERM` -> 30s `SIGKILL` delay |
| **NET Namespace** | `eth0`, loopback, routing tables, `iptables` | Separate network stack | `localhost` inside container != host `localhost` |
| **MNT Namespace** | Filesystem mount points (`overlay2`) | Isolated root directory | Writing to container rootfs fills node disk |
| **IPC / UTS** | Shared memory (`/dev/shm`) & hostname | IPC / hostname | PyTorch `DataLoader` crashes with `Bus error` when `/dev/shm` is 64MB |
| **cgroups v2 CPU** | `cpu.max` (`quota period`, e.g. `100000 100000`) | Thread CPU quota | **CPU Throttling** (`nr_throttled` spikes latency) |
| **cgroups v2 Memory** | `memory.max`, `memory.high`, PSI (`memory.pressure`) | `-Xmx` heap limit | **OOMKilled (Exit Code 137)** via kernel OOM killer |

#### How `cgroups v2` CPU Throttling Works (CFS Bandwidth Control)
When Kubernetes sets `resources.limits.cpu: "500m"`, the kubelet writes `50000 100000` into `/sys/fs/cgroup/cpu.max` (50,000 microseconds of CPU time per 100,000-microsecond = 100ms period).
- Suppose your FastAPI service runs with 4 Uvicorn workers (or a multi-threaded NumPy/PyTorch call) and all 4 threads wake up simultaneously to process a burst.
- Together, 4 threads consume `50ms` of CPU time in just **12.5ms of wall-clock time**!
- For the remaining **87.5ms** of that 100ms window, the Linux kernel **freezes the entire cgroup**. Your p99 latency jumps from 15ms to 100ms+ even though average CPU utilization looks like only 50%!

#### How `cgroups v2` OOMKilled (`Exit Code 137`) Works
Exit code `137 = 128 + 9` (`SIGKILL`). Unlike Python's `MemoryError` (which happens if `malloc()` fails), Linux **overcommits** virtual memory. Your Python process allocates pages lazily; when physical RSS + page cache exceeds `memory.max`, the kernel's `cgroup_oom` killer immediately sends `SIGKILL` (`-9`) to the largest memory consumer in the cgroup—**no Python `try/except`, no `finally`, no graceful shutdown**.

```python
"""
cgroup_v2_inspector.py — Production diagnostics script to inspect cgroups v2 limits,
CPU throttling, and memory pressure from inside a Python container.
Run inside any Linux container or WSL2 environment: `python cgroup_v2_inspector.py`
"""
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class CgroupStats:
    """Snapshot of cgroups v2 resource limits and pressure metrics."""

    cpu_quota_us: int | None
    cpu_period_us: int | None
    nr_periods: int
    nr_throttled: int
    throttled_usec: int
    memory_current_bytes: int
    memory_max_bytes: int | None
    memory_oom_kills: int

    @property
    def throttle_ratio_pct(self) -> float:
        """Percentage of CFS periods where this container was frozen by the kernel."""
        if self.nr_periods == 0:
            return 0.0
        return (self.nr_throttled / self.nr_periods) * 100.0

    @property
    def memory_utilization_pct(self) -> float | None:
        """Current memory usage as a percentage of cgroup memory.max."""
        if not self.memory_max_bytes:
            return None
        return (self.memory_current_bytes / self.memory_max_bytes) * 100.0


def _read_kv_file(path: Path) -> dict[str, int]:
    """Parse space-separated `key value` metrics from a cgroup v2 stat file."""
    metrics: dict[str, int] = {}
    if not path.exists():
        return metrics
    for line in path.read_text(encoding="utf-8").splitlines():
        parts = line.strip().split()
        if len(parts) == 2 and parts[1].isdigit():
            metrics[parts[0]] = int(parts[1])
    return metrics


def read_cgroup_v2_stats(cgroup_root: Path = Path("/sys/fs/cgroup")) -> CgroupStats:
    """Read cgroups v2 CPU and memory telemetry for the current container."""
    cpu_max_path = cgroup_root / "cpu.max"
    cpu_quota: int | None = None
    cpu_period: int | None = None
    if cpu_max_path.exists():
        raw_quota, raw_period = cpu_max_path.read_text(encoding="utf-8").strip().split()
        cpu_quota = None if raw_quota == "max" else int(raw_quota)
        cpu_period = int(raw_period)

    cpu_stat = _read_kv_file(cgroup_root / "cpu.stat")

    mem_cur_path = cgroup_root / "memory.current"
    mem_current = int(mem_cur_path.read_text(encoding="utf-8").strip()) if mem_cur_path.exists() else 0

    mem_max_path = cgroup_root / "memory.max"
    mem_max: int | None = None
    if mem_max_path.exists():
        raw_max = mem_max_path.read_text(encoding="utf-8").strip()
        mem_max = None if raw_max == "max" else int(raw_max)

    mem_events = _read_kv_file(cgroup_root / "memory.events")

    return CgroupStats(
        cpu_quota_us=cpu_quota,
        cpu_period_us=cpu_period,
        nr_periods=cpu_stat.get("nr_periods", 0),
        nr_throttled=cpu_stat.get("nr_throttled", 0),
        throttled_usec=cpu_stat.get("throttled_usec", 0),
        memory_current_bytes=mem_current,
        memory_max_bytes=mem_max,
        memory_oom_kills=mem_events.get("oom_kill", 0),
    )


if __name__ == "__main__":
    stats = read_cgroup_v2_stats()
    print(f"CPU Quota / Period : {stats.cpu_quota_us} / {stats.cpu_period_us} us")
    print(f"CPU Throttle Ratio : {stats.throttle_ratio_pct:.2f}% ({stats.nr_throttled}/{stats.nr_periods})")
    print(f"Memory Current     : {stats.memory_current_bytes / (1024 ** 2):.1f} MiB")
    if stats.memory_utilization_pct is not None:
        print(f"Memory Utilization : {stats.memory_utilization_pct:.1f}%")
    print(f"Kernel OOM Kills   : {stats.memory_oom_kills}")
```

### 6.2 `systemd` Socket Activation, Watchdogs & `journald` (Bare-Metal / VM Deployments)

When deploying Python services directly on Linux VMs (EC2, GCP Compute Engine, bare-metal) without Kubernetes, **`systemd`** is your process supervisor. Two production superpowers most tutorials skip are **Socket Activation** (zero-downtime restarts) and **`journald` structured logging**.

- **Socket Activation (`docs-viewer.socket`)**: `systemd` opens and binds TCP port `8000` *before* your Python process even starts. During a deploy (`systemctl restart docs-viewer.service`), incoming TCP connections queue safely in the kernel's `listen()` backlog instead of failing with `ECONNREFUSED`.
- **Notify Watchdog (`Type=notify` + `WatchdogSec=30s`)**: Your Python service sends `READY=1` and periodic `WATCHDOG=1` heartbeats to `$NOTIFY_SOCKET`. If the event loop deadlocks, `systemd` automatically restarts the hung process.

```ini
# /etc/systemd/system/docs-viewer.socket
[Unit]
Description=Docs Viewer FastAPI Socket

[Socket]
ListenStream=0.0.0.0:8000
Backlog=2048
ReusePort=true

[Install]
WantedBy=sockets.target
```

```ini
# /etc/systemd/system/docs-viewer.service
[Unit]
Description=Docs Viewer FastAPI Service
Requires=docs-viewer.socket
After=network-online.target docs-viewer.socket

[Service]
Type=exec
User=appuser
Group=appuser
WorkingDirectory=/opt/docs_viewer
Environment="PYTHONUNBUFFERED=1"
ExecStart=/opt/docs_viewer/.venv/bin/uvicorn app.main:app --fd 3 --workers 4
Restart=always
RestartSec=3s
# Hardening flags equivalent to K8s securityContext
NoNewPrivileges=true
ProtectSystem=strict
ProtectHome=true
ReadWritePaths=/var/log/docs_viewer
PrivateTmp=true
# cgroups v2 limits directly in systemd
MemoryMax=1G
CPUQuota=200%

# View logs with: journalctl -u docs-viewer.service -f -o json-pretty
StandardOutput=journal
StandardError=journal
SyslogIdentifier=docs-viewer

[Install]
WantedBy=multi-user.target
```

---

## 7. Docker Internals: `overlay2` UnionFS, `uv` Cache Mounts & Container Hardening

### 7.1 How `overlay2` UnionFS Layers Actually Work

Every `RUN`, `COPY`, and `ADD` instruction in a `Dockerfile` creates an immutable **read-only layer** (`lowerdir`) stacked in `/var/lib/docker/overlay2`. At container startup, Docker mounts a single writable **copy-on-write (CoW)** layer (`upperdir`) on top and exposes the unified view at `merged/`.

```mermaid
flowchart TD
    classDef rw fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef ro fill:#0f172a,stroke:#6366f1,stroke-width:2px,color:#f8fafc

    subgraph MERGED["Container Runtime View (merged/)"]
        UP["upperdir (Read-Write CoW): Runtime logs, /tmp writes"]:::rw
        L3["lowerdir 3: COPY src/ /app/src/ (120 KB)"]:::ro
        L2["lowerdir 2: RUN uv sync --frozen --no-dev (180 MB)"]:::ro
        L1["lowerdir 1: python:3.12-slim base OS (130 MB)"]:::ro
        UP --> L3 --> L2 --> L1
    end
```

**Why Layer Ordering & Whiteout Files Matter**:
1. If you `RUN pip install ...` and then in a *later* `RUN rm -rf /root/.cache`, the cache is **still inside the earlier layer**! Docker merely writes a `.wh.<filename>` **whiteout file** in the upper layer to hide it, so your image size never shrinks.
2. Put **frequently changing files** (`COPY src/ ...`) at the **very bottom** of the `Dockerfile`, and **rarely changing dependency files** (`pyproject.toml`, `uv.lock`) above them so Docker reuses cached layers.

### 7.2 Production-Hardened Multi-Stage `Dockerfile` with `uv` + `--mount=type=cache`

```dockerfile
# syntax=docker/dockerfile:1.7
# ==============================================================================
# STAGE 1: Builder — compile wheels & install dependencies with uv cache mount
# ==============================================================================
FROM python:3.12-slim-bookworm AS builder

# Copy the static `uv` binary directly from Astral's official distroless image
COPY --from=ghcr.io/astral-sh/uv:0.5.14 /uv /uvx /bin/

ENV UV_COMPILE_BYTECODE=1 \
    UV_LINK_MODE=copy \
    UV_PYTHON_DOWNLOADS=never

WORKDIR /app

# 1. Install ONLY dependencies first (cached unless pyproject.toml or uv.lock changes)
#    --mount=type=cache persists uv's wheel/HTTP cache on the BuildKit host across builds
#    without baking a single byte of cache into the image layers!
RUN --mount=type=cache,target=/root/.cache/uv \
    --mount=type=bind,source=uv.lock,target=uv.lock \
    --mount=type=bind,source=pyproject.toml,target=pyproject.toml \
    uv sync --frozen --no-install-project --no-dev

# 2. Copy application source and install the project itself
COPY pyproject.toml uv.lock ./
COPY src/ ./src/
RUN --mount=type=cache,target=/root/.cache/uv \
    uv sync --frozen --no-dev --no-editable


# ==============================================================================
# STAGE 2: Runtime — minimal, non-root, read-only rootfs ready
# ==============================================================================
FROM python:3.12-slim-bookworm AS runtime

# Create unprivileged system user with no home directory or login shell
RUN groupadd --gid 10001 appgroup && \
    useradd --uid 10001 --gid appgroup --no-create-home --shell /usr/sbin/nologin appuser

WORKDIR /app

# Copy ONLY the virtual environment and source code from builder (no uv, no gcc, no cache)
COPY --from=builder --chown=appuser:appgroup /app/.venv /app/.venv
COPY --from=builder --chown=appuser:appgroup /app/src /app/src

# Put venv on PATH and disable Python stdout buffering + .pyc writes (read-only rootfs!)
ENV PATH="/app/.venv/bin:$PATH" \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

USER 10001:10001
EXPOSE 8000

# Use exec-form JSON array so uvicorn becomes PID 1 and receives SIGTERM directly
ENTRYPOINT ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
```

To run this container locally with **full CIS Docker Benchmark hardening** (`CAP_DROP=ALL`, `read-only` rootfs, `no-new-privileges`):
```bash
docker build -t docs-viewer:hardened .
docker run --rm -p 8000:8000 \
  --read-only \
  --tmpfs /tmp:rw,noexec,nosuid,size=64m \
  --cap-drop=ALL \
  --security-opt=no-new-privileges:true \
  --memory=512m --cpus=1.0 \
  docs-viewer:hardened
```

---

## 8. Kubernetes Pod Lifecycle, Zero-Downtime Probes & Traffic Engineering

### 8.1 The 3 Probes: `startupProbe`, `readinessProbe`, `livenessProbe`

| Probe | Purpose | What Happens on Failure | When to Use |
| :--- | :--- | :--- | :--- |
| **`startupProbe`** | Protects slow-booting apps (ML models, DB migrations) | Blocks `readiness`/`liveness` until it succeeds; kills Pod if `failureThreshold` exceeded | Any app taking > 10s to boot |
| **`readinessProbe`** | Controls whether Pod receives Service traffic | Removes Pod IP from `EndpointSlice` (NO container restart!) | Temporary overload, DB pool warmup, graceful drain |
| **`livenessProbe`** | Detects deadlocked / wedged processes | Kubelet **kills and restarts** the container (`CrashLoopBackOff` if repeated) | Event-loop freeze, unrecoverable deadlock |

> **Golden Rule**: **NEVER** check external dependencies (Postgres, Redis, OpenAI API) inside `livenessProbe`! If Postgres blips for 10 seconds, a bad `livenessProbe` will restart *every single Pod in your cluster simultaneously*, turning a minor DB hiccup into a total outage. Check external dependencies in `readinessProbe` (or better yet, handle them with circuit breakers).

### 8.2 Zero-Downtime Shutdown: Why `preStop: sleep 10` Is Mandatory

When Kubernetes deletes a Pod (during a rolling deploy or HPA scale-down), **two things happen asynchronously in parallel**:
1. The Kubelet sends `SIGTERM` to your container (`PID 1`).
2. The Control Plane updates the `EndpointSlice` and notifies `kube-proxy` / CoreDNS / Ingress controllers on every node to stop sending traffic to that Pod's IP.

Because `kube-proxy` (`iptables` / IPVS) updates take **1–5 seconds** to propagate across all nodes, if your FastAPI app exits immediately on `SIGTERM` in 50ms, **in-flight requests still routed by stale `iptables` rules will fail with `502 Bad Gateway` / `Connection Reset`**!

**The Fix**:
1. Add a `lifecycle.preStop` hook that sleeps `10s` (while `readinessProbe` fails and `EndpointSlice` propagation completes).
2. Set `terminationGracePeriodSeconds: 45` so your app has time to finish active requests after `SIGTERM`.

### 8.3 Production Kubernetes Manifests (SecurityContext + Probes + PDB + HPA)

```yaml
# k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: docs-viewer
  labels:
    app.kubernetes.io/name: docs-viewer
spec:
  replicas: 3
  revisionHistoryLimit: 5
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0  # Zero capacity drop during deploys
  selector:
    matchLabels:
      app.kubernetes.io/name: docs-viewer
  template:
    metadata:
      labels:
        app.kubernetes.io/name: docs-viewer
    spec:
      terminationGracePeriodSeconds: 45
      securityContext:
        runAsNonRoot: true
        runAsUser: 10001
        runAsGroup: 10001
        fsGroup: 10001
        seccompProfile:
          type: RuntimeDefault
      containers:
        - name: api
          image: ghcr.io/org/docs-viewer:1.4.2
          ports:
            - name: http
              containerPort: 8000
          securityContext:
            allowPrivilegeEscalation: false
            readOnlyRootFilesystem: true
            capabilities:
              drop: ["ALL"]
          volumeMounts:
            - name: tmp-dir
              mountPath: /tmp
          resources:
            requests:
              cpu: "250m"
              memory: "256Mi"
            limits:
              # Tip: Many teams omit CPU limits (keep memory limits!) to avoid CFS throttling
              cpu: "1000m"
              memory: "512Mi"
          startupProbe:
            httpGet:
              path: /health/live
              port: http
            periodSeconds: 2
            failureThreshold: 30  # Up to 60s to boot
          readinessProbe:
            httpGet:
              path: /health/ready
              port: http
            periodSeconds: 5
            timeoutSeconds: 2
            failureThreshold: 2
          livenessProbe:
            httpGet:
              path: /health/live
              port: http
            periodSeconds: 10
            timeoutSeconds: 2
            failureThreshold: 3
          lifecycle:
            preStop:
              exec:
                command: ["/bin/sh", "-c", "sleep 10"]
      volumes:
        - name: tmp-dir
          emptyDir:
            medium: Memory
            sizeLimit: 64Mi
---
# k8s/pdb.yaml — Guarantees at least 2 Pods stay up during node drains/upgrades
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata:
  name: docs-viewer-pdb
spec:
  minAvailable: 2
  selector:
    matchLabels:
      app.kubernetes.io/name: docs-viewer
---
# k8s/hpa.yaml — Autoscale on CPU AND custom Prometheus HTTP RPS metric
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: docs-viewer-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: docs-viewer
  minReplicas: 3
  maxReplicas: 20
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 300  # Wait 5m before scaling down to prevent flapping
      policies:
        - type: Percent
          value: 25
          periodSeconds: 60
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
    - type: Pods
      pods:
        metric:
          name: http_requests_per_second
        target:
          type: AverageValue
          averageValue: "50"
```

### 8.4 FastAPI Health & Graceful Shutdown Implementation

```python
"""
health_and_shutdown.py — Production FastAPI health endpoints (/health/live, /health/ready)
with lifespan resource management and readiness drain flag.
"""
from __future__ import annotations

import asyncio
from contextlib import asynccontextmanager
from dataclasses import dataclass

from fastapi import FastAPI, Response, status


@dataclass
class AppState:
    is_ready: bool = False
    is_shutting_down: bool = False


state = AppState()


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Initialize pools/models on startup and drain gracefully on SIGTERM."""
    # Startup: warm up DB pool / load tokenizer
    await asyncio.sleep(0.05)
    state.is_ready = True
    try:
        yield
    finally:
        # Shutdown: mark not-ready immediately, then close pools cleanly
        state.is_shutting_down = True
        state.is_ready = False
        await asyncio.sleep(0.05)


app = FastAPI(title="Production Health Demo", lifespan=lifespan)


@app.get("/health/live", status_code=status.HTTP_200_OK)
async def liveness() -> dict[str, str]:
    """Liveness: ONLY proves the event loop is responsive. Never call external DBs here."""
    return {"status": "alive"}


@app.get("/health/ready")
async def readiness(response: Response) -> dict[str, str]:
    """Readiness: Returns 503 during startup or SIGTERM drain so EndpointSlice removes Pod."""
    if not state.is_ready or state.is_shutting_down:
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE
        return {"status": "not_ready"}
    return {"status": "ready"}
```

---

## 9. Helm Charts, `--atomic` Rollbacks & ConfigMap Checksum Rollouts

### 9.1 Why Plain `kubectl apply` Breaks in Production

Raw YAML manifests work for 1 service in 1 environment. In production, you have `dev`, `staging`, and `prod` with different replica counts, resource limits, ingress hosts, and secret references. **Helm** packages Kubernetes YAML into parameterized templates.

#### Critical Helm Production Gotcha: ConfigMap Changes Don't Restart Pods!
If you update an environment variable in `ConfigMap` (`configmap.yaml`) and run `helm upgrade`, Kubernetes updates the `ConfigMap` object—but **existing Pods keep running with the old environment variables** until they restart!
- **The Fix**: Compute `sha256sum` of the `ConfigMap` template inside `Deployment.spec.template.metadata.annotations` (`checksum/config: {{ include (print $.Template.BasePath "/configmap.yaml") . | sha256sum }}`). Whenever config changes, the Pod template hash changes, triggering an automatic zero-downtime `RollingUpdate`.

### 9.2 Production Helm Chart Structure & Templates

```text
charts/docs-viewer/
├── Chart.yaml
├── values.yaml
├── values-prod.yaml
└── templates/
    ├── _helpers.tpl
    ├── configmap.yaml
    ├── deployment.yaml
    ├── service.yaml
    ├── pdb.yaml
    └── hpa.yaml
```

```yaml
# charts/docs-viewer/templates/_helpers.tpl
{{- define "docs-viewer.fullname" -}}
{{- printf "%s-%s" .Release.Name .Chart.Name | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "docs-viewer.labels" -}}
app.kubernetes.io/name: {{ .Chart.Name }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end -}}
```

```yaml
# charts/docs-viewer/templates/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ include "docs-viewer.fullname" . }}
  labels:
    {{- include "docs-viewer.labels" . | nindent 4 }}
spec:
  replicas: {{ .Values.replicaCount }}
  selector:
    matchLabels:
      app.kubernetes.io/name: {{ .Chart.Name }}
      app.kubernetes.io/instance: {{ .Release.Name }}
  template:
    metadata:
      labels:
        app.kubernetes.io/name: {{ .Chart.Name }}
        app.kubernetes.io/instance: {{ .Release.Name }}
      annotations:
        # Forces rolling restart whenever configmap.yaml changes!
        checksum/config: {{ include (print $.Template.BasePath "/configmap.yaml") . | sha256sum }}
    spec:
      containers:
        - name: api
          image: "{{ .Values.image.repository }}:{{ .Values.image.tag | default .Chart.AppVersion }}"
          imagePullPolicy: {{ .Values.image.pullPolicy }}
          envFrom:
            - configMapRef:
                name: {{ include "docs-viewer.fullname" . }}-config
          resources:
            {{- toYaml .Values.resources | nindent 12 }}
```

### 9.3 Safe Helm Upgrade & Rollback Commands

```bash
# Always lint and dry-run templates in CI before touching a cluster
helm lint ./charts/docs-viewer -f ./charts/docs-viewer/values-prod.yaml
helm template docs-viewer ./charts/docs-viewer -f ./charts/docs-viewer/values-prod.yaml > rendered.yaml

# --atomic automatically rolls back to the previous working revision if Pods fail readiness within --timeout!
helm upgrade --install docs-viewer ./charts/docs-viewer \
  --namespace prod --create-namespace \
  -f ./charts/docs-viewer/values-prod.yaml \
  --set image.tag="${GITHUB_SHA}" \
  --atomic \
  --timeout 5m \
  --cleanup-on-fail

# Inspect release history & manually rollback if needed
helm history docs-viewer -n prod
helm rollback docs-viewer 4 -n prod --wait
```

---

## 10. Enterprise CI/CD: Matrix Testing, Trivy SARIF, Cosign & ArgoCD Sync Waves

### 10.1 Supply Chain Security Pipeline Architecture

Modern production CI/CD does not just run `pytest` and `docker push`. It enforces **SLSA-aligned supply chain security**:
1. **Matrix Testing**: Run tests across Python `3.11`, `3.12`, `3.13` in parallel.
2. **SBOM & Vulnerability Scanning (Trivy)**: Scan the built container image for OS (`apt`) and Python (`uv.lock`) CVEs; upload SARIF results directly to GitHub Security tab and fail the build on `CRITICAL` fixable CVEs.
3. **Keyless Cryptographic Image Signing (Sigstore Cosign)**: Sign the immutable image **digest** (`@sha256:...`, never mutable `:latest` tags!) using GitHub OIDC tokens so Kubernetes Admission Controllers (Kyverno / OPA Gatekeeper) can block unsigned images.
4. **ArgoCD GitOps Sync Waves**: Update the GitOps repo with the signed digest; ArgoCD applies resources in deterministic order (`Wave -1`: Namespace/Secrets/Migrations -> `Wave 0`: Deployment/Service -> `Wave 1`: Ingress/Smoke Test Job).

### 10.2 Complete Enterprise `.github/workflows/release-gitops.yml`

```yaml
name: Enterprise Python CI/CD & GitOps

on:
  push:
    branches: [main]
  pull_request:
    branches: [main]

permissions:
  contents: read
  packages: write
  security-events: write  # Needed for Trivy SARIF upload
  id-token: write         # Needed for Cosign keyless OIDC signing

env:
  REGISTRY: ghcr.io
  IMAGE_NAME: ${{ github.repository }}/docs-viewer

jobs:
  test-matrix:
    runs-on: ubuntu-latest
    strategy:
      fail-fast: false
      matrix:
        python-version: ["3.11", "3.12", "3.13"]
    steps:
      - uses: actions/checkout@v4
      - uses: astral-sh/setup-uv@v4
        with:
          python-version: ${{ matrix.python-version }}
          enable-cache: true
      - run: uv sync --frozen --all-extras
      - run: uv run ruff check src tests
      - run: uv run mypy src
      - run: uv run pytest -v --cov=src --cov-report=xml

  build-scan-sign:
    needs: test-matrix
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    outputs:
      image_digest: ${{ steps.build.outputs.digest }}
    steps:
      - uses: actions/checkout@v4

      - uses: docker/setup-buildx-action@v3

      - uses: docker/login-action@v3
        with:
          registry: ${{ env.REGISTRY }}
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - id: build
        uses: docker/build-push-action@v6
        with:
          context: .
          file: docs_viewer/Dockerfile
          push: true
          cache-from: type=gha
          cache-to: type=gha,mode=max
          tags: |
            ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}:${{ github.sha }}

      - name: Scan Image with Trivy (SARIF + Fail on CRITICAL)
        uses: aquasecurity/trivy-action@0.28.0
        with:
          image-ref: ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}@${{ steps.build.outputs.digest }}
          format: sarif
          output: trivy-results.sarif
          severity: CRITICAL,HIGH
          exit-code: "1"
          ignore-unfixed: true

      - name: Upload Trivy SARIF to GitHub Security
        if: always()
        uses: github/codeql-action/upload-sarif@v3
        with:
          sarif_file: trivy-results.sarif

      - name: Install Cosign & Sign Immutable Digest
        uses: sigstore/cosign-installer@v3.7.0
      - run: |
          cosign sign --yes \
            "${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}@${{ steps.build.outputs.digest }}"
```

### 10.3 ArgoCD Application & Sync Waves

```yaml
# gitops/argocd-app.yaml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: docs-viewer-prod
  namespace: argocd
spec:
  project: default
  source:
    repoURL: https://github.com/org/gitops-manifests.git
    targetRevision: main
    path: apps/docs-viewer/prod
  destination:
    server: https://kubernetes.default.svc
    namespace: prod
  syncPolicy:
    automated:
      prune: true      # Delete K8s resources removed from Git
      selfHeal: true   # Revert manual `kubectl edit` drift automatically
    syncOptions:
      - CreateNamespace=true
      - ServerSideApply=true
---
# Example PreSync DB Migration Hook (runs BEFORE Deployment wave 0)
apiVersion: batch/v1
kind: Job
metadata:
  name: docs-viewer-db-migrate
  annotations:
    argocd.argoproj.io/hook: PreSync
    argocd.argoproj.io/hook-delete-policy: BeforeHookCreation
spec:
  backoffLimit: 2
  template:
    spec:
      restartPolicy: Never
      containers:
        - name: alembic
          image: ghcr.io/org/docs-viewer:1.4.2
          command: ["alembic", "upgrade", "head"]
```

---

## 11. Complete Deployment & Kubernetes Troubleshooting Reference Table

| Symptom / Status | Root Cause | Diagnostic Command | Exact Fix |
| :--- | :--- | :--- | :--- |
| **`OOMKilled` (Exit `137`)** | Container RSS + page cache exceeded `memory.max` | `kubectl describe pod <pod>` / `dmesg -T \| grep -i oom` | Increase `resources.limits.memory`, cap Uvicorn `--workers`, stream large files |
| **p99 Latency Spikes at Low CPU** | `cgroups v2` CFS CPU throttling (`nr_throttled` high) | `cat /sys/fs/cgroup/cpu.stat` | Remove `limits.cpu` (keep `requests.cpu`) or tune thread pools |
| **`502 Bad Gateway` on Deploy** | App exited before `EndpointSlice`/`iptables` updated | Check Ingress logs during `kubectl rollout restart` | Add `preStop: sleep 10` + `terminationGracePeriodSeconds: 45` |
| **`CrashLoopBackOff` (Exit `1`)** | App crashes on boot (missing env var, bad DB URL) | `kubectl logs <pod> --previous` | Fix config/secrets; use `startupProbe` if boot is simply slow |
| **30s Hang on `kubectl delete pod`** | Shell wrapper (`sh -c`) swallowed `SIGTERM`, `PID 1` ignored it | `ps -ef` inside container (`PID 1` is `/bin/sh`) | Use JSON exec form `ENTRYPOINT ["uvicorn", ...]` or `tini` |
| **PyTorch `Bus error` (SIGBUS)** | `/dev/shm` defaults to `64Mi` in Docker/K8s | `df -h /dev/shm` | Mount `emptyDir: { medium: Memory, sizeLimit: 2Gi }` at `/dev/shm` |
| **Read-Only Rootfs Crash** | Python tries writing `.pyc` or temp files to `/` | `Read-only file system` in logs | Set `PYTHONDONTWRITEBYTECODE=1` + mount `emptyDir` on `/tmp` |
| **Helm `upgrade` Stuck `pending-upgrade`** | Previous `helm upgrade` was Ctrl-C'd or timed out | `helm history <release>` | Run `helm rollback <release> <last-good-rev>` or use `--atomic` |

---

## 12. Production War Room RCAs (Real-World Outage Case Studies)

### RCA #1: The Mysterious 100ms p99 Latency Spike at 35% CPU Utilization
- **Incident**: A FastAPI ML inference gateway had `requests.cpu: 500m`, `limits.cpu: 500m`. Average CPU on Grafana was only `35%`, yet every 5 minutes p99 latency spiked from `12ms` to `140ms`.
- **Root Cause**: A background thread pool (`ThreadPoolExecutor`) woke up 8 threads simultaneously for a 20ms burst. Those 8 threads burned the entire `50ms` cgroup CPU quota in `6.25ms` of wall time, causing the Linux CFS bandwidth controller to freeze the Pod for the remaining `93.75ms` of the 100ms period (`nr_throttled` was 42%).
- **Fix**: Removed `resources.limits.cpu` (kept `requests.cpu: 500m` for bin-packing) and switched NumPy/BLAS `OMP_NUM_THREADS=1`. p99 dropped to `14ms` permanently.

### RCA #2: `502 Bad Gateway` Wave During Every Rolling Deploy
- **Incident**: Every production deploy caused ~40 `502 Bad Gateway` errors over a 3-second window, even with `maxUnavailable: 0`.
- **Root Cause**: Uvicorn received `SIGTERM` and closed its listening socket in `30ms`. Meanwhile, AWS ALB / `kube-proxy` took ~3 seconds to propagate `EndpointSlice` removal across 25 nodes and drain keep-alive connections.
- **Fix**: Added `lifecycle.preStop` (`sleep 10`), `terminationGracePeriodSeconds: 45`, and `--timeout-graceful-shutdown 25` to Uvicorn. Zero `502`s across 200+ subsequent deploys.

### RCA #3: `OOMKilled (Exit 137)` on Large File Uploads Despite Small Python Objects
- **Incident**: A FastAPI document ingestion service (`limits.memory: 512Mi`) crashed with `Exit Code 137` whenever a user uploaded a 180MB PDF, even though `tracemalloc` showed only 90MB of Python heap.
- **Root Cause**: `await file.read()` loaded the entire 180MB into bytes, then `pypdf` decompressed streams into another 250MB, plus 4 Uvicorn workers each held ~70MB base RSS. Total cgroup RSS hit `520Mi` -> kernel `cgroup_oom` sent `SIGKILL`.
- **Fix**: Streamed uploads in 1MB chunks to `/tmp` (`emptyDir`), reduced Uvicorn workers to 2 with `--limit-max-requests 1000`, and raised memory limit to `1Gi`.

### RCA #4: `30-Second Shutdown Freeze` Because `PID 1` Was `/bin/sh`
- **Incident**: Pods always took exactly 30 seconds to terminate during `kubectl rollout restart`, stalling deployments for 10+ minutes.
- **Root Cause**: `Dockerfile` used shell-form `CMD uvicorn app.main:app` instead of exec-form `CMD ["uvicorn", "app.main:app"]`. `/bin/sh` became `PID 1`, and `/bin/sh` does **not** forward `SIGTERM` to child processes. Kubelet waited 30s (`terminationGracePeriodSeconds`) and sent `SIGKILL`.
- **Fix**: Switched to JSON exec-form `ENTRYPOINT ["uvicorn", ...]` (or `exec uvicorn` in entrypoint scripts). Graceful shutdown completed in `1.2s`.

### RCA #5: PyTorch `DataLoader` Crashed with `SIGBUS (Bus error)` in Kubernetes
- **Incident**: A batch embedding job worked on laptops (`docker-compose`) but crashed in Kubernetes with `RuntimeError: DataLoader worker (pid 42) is killed by signal: Bus error`.
- **Root Cause**: PyTorch multiprocessing `DataLoader(num_workers=4)` shares tensors via POSIX shared memory (`/dev/shm`). Kubernetes defaults `/dev/shm` to `64Mi` unless explicitly mounted.
- **Fix**: Mounted an in-memory `emptyDir` (`medium: Memory`, `sizeLimit: 2Gi`) at `/dev/shm` in the Pod spec.

### RCA #6: ConfigMap Hotfix Never Applied to Running Pods
- **Incident**: An on-call engineer updated `RATE_LIMIT_PER_MIN` in Helm `values.yaml` and ran `helm upgrade`, but production continued using the old rate limit for 3 days.
- **Root Cause**: `helm upgrade` updated the `ConfigMap`, but because `Deployment` spec hadn't changed, Kubernetes did not trigger a `RollingUpdate`.
- **Fix**: Added `checksum/config: {{ include ... | sha256sum }}` annotation to `Deployment.spec.template.metadata.annotations`.

---

## 13. Runnable Pre-Flight Deployment Validator (`preflight_check.py`)

Run this script in CI or locally before deploying any Python container to Kubernetes to catch common misconfigurations (missing non-root `USER`, shell-form `CMD`, missing `preStop`, missing `readOnlyRootFilesystem`, or `latest` image tags).

```python
"""
preflight_check.py — Static production readiness validator for Dockerfiles & K8s YAML.
Usage: python preflight_check.py
"""
from __future__ import annotations

import re
from dataclasses import dataclass


@dataclass(frozen=True)
class Finding:
    severity: str  # "ERROR" | "WARN"
    target: str
    message: str


def audit_dockerfile(content: str) -> list[Finding]:
    """Validate Dockerfile against production security & signal-handling best practices."""
    findings: list[Finding] = []
    lines = [ln.strip() for ln in content.splitlines() if ln.strip() and not ln.strip().startswith("#")]

    has_user = any(ln.upper().startswith("USER ") and "root" not in ln.lower() for ln in lines)
    if not has_user:
        findings.append(Finding("ERROR", "Dockerfile", "Missing non-root USER instruction."))

    for ln in lines:
        if ln.upper().startswith("FROM ") and ":latest" in ln.lower():
            findings.append(Finding("ERROR", "Dockerfile", f"Mutable ':latest' base image tag: {ln}"))
        if ln.upper().startswith(("CMD ", "ENTRYPOINT ")) and "[" not in ln:
            findings.append(
                Finding("ERROR", "Dockerfile", f"Shell-form {ln.split()[0]} swallows SIGTERM; use JSON exec form.")
            )

    if not any("PYTHONDONTWRITEBYTECODE=1" in ln for ln in lines):
        findings.append(Finding("WARN", "Dockerfile", "Set PYTHONDONTWRITEBYTECODE=1 for read-only rootfs."))

    return findings


def audit_k8s_manifest(yaml_text: str) -> list[Finding]:
    """Lightweight static audit for critical K8s Deployment production fields."""
    findings: list[Finding] = []
    required_patterns = {
        "readinessProbe": ("ERROR", "Missing readinessProbe — traffic may hit unready Pods."),
        "livenessProbe": ("WARN", "Missing livenessProbe — wedged event loops won't auto-restart."),
        "preStop": ("ERROR", "Missing lifecycle.preStop sleep — rolling deploys will drop in-flight traffic (502s)."),
        "runAsNonRoot: true": ("ERROR", "Missing securityContext.runAsNonRoot: true."),
        "readOnlyRootFilesystem: true": ("WARN", "Consider readOnlyRootFilesystem: true for immutability."),
        "drop:": ("WARN", "Drop ALL Linux capabilities in container securityContext."),
    }
    for pattern, (sev, msg) in required_patterns.items():
        if pattern not in yaml_text:
            findings.append(Finding(sev, "K8s Deployment", msg))

    if re.search(r"image:\s+\S+:latest\b", yaml_text):
        findings.append(Finding("ERROR", "K8s Deployment", "Avoid mutable ':latest' image tags in Kubernetes."))

    return findings


if __name__ == "__main__":
    sample_dockerfile = """
    FROM python:3.12-slim-bookworm
    ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
    USER 10001:10001
    ENTRYPOINT ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
    """
    sample_k8s = """
    apiVersion: apps/v1
    kind: Deployment
    spec:
      template:
        spec:
          securityContext:
            runAsNonRoot: true
          containers:
            - name: api
              image: ghcr.io/org/docs-viewer:1.4.2
              securityContext:
                readOnlyRootFilesystem: true
                capabilities:
                  drop: ["ALL"]
              readinessProbe:
                httpGet: { path: /health/ready, port: 8000 }
              livenessProbe:
                httpGet: { path: /health/live, port: 8000 }
              lifecycle:
                preStop:
                  exec: { command: ["/bin/sh", "-c", "sleep 10"] }
    """
    all_findings = audit_dockerfile(sample_dockerfile) + audit_k8s_manifest(sample_k8s)
    if not all_findings:
        print("ALL PRE-FLIGHT CHECKS PASSED!")
    else:
        for f in all_findings:
            print(f"[{f.severity}] {f.target}: {f.message}")
```

---

## 14. Kubernetes Networking Internals: `EndpointSlice`, CoreDNS `ndots:5` & `NetworkPolicy`

### 14.1 How a Packet Reaches Your Python Pod

When a client calls `http://docs-viewer-svc.prod.svc.cluster.local/api/docs`:
1. **CoreDNS Resolution**: The calling Pod's `/etc/resolv.conf` resolves `docs-viewer-svc.prod.svc.cluster.local` to a virtual `ClusterIP` (e.g., `10.96.42.10`).
2. **`kube-proxy` / eBPF NAT**: The kernel intercepts traffic to `10.96.42.10:80` using `iptables` DNAT rules, IPVS hash tables, or **Cilium eBPF** socket-level load balancing, and rewrites the destination to one of the healthy Pod IPs listed in the `EndpointSlice`.
3. **Overlay / CNI Routing**: Packets travel across the CNI (Calico VXLAN/BGP, Cilium, AWS VPC CNI) directly to the target Pod's `eth0` veth pair.

#### The Infamous CoreDNS `ndots:5` Latency Trap
By default, Kubernetes writes `options ndots:5` into every Pod's `/etc/resolv.conf`.
- What does `ndots:5` mean? Any hostname with **fewer than 5 dots** (like `api.openai.com` — 2 dots, or `postgres.rds.amazonaws.com` — 3 dots) is treated as *relative*, so `glibc`/`musl` tries **4–5 sequential DNS searches** (`api.openai.com.prod.svc.cluster.local`, `.svc.cluster.local`, `.cluster.local`, ...) **before** finally querying `api.openai.com.`!
- That multiplies external DNS queries by **5x–10x** (both `A` and `AAAA` records), causing CoreDNS CPU spikes and random 5-second `Temporary failure in name resolution` timeouts!
- **The Fix**: Add `dnsConfig: options: [{ name: ndots, value: "2" }]` in your Pod `spec`, or use trailing dots in external URLs where supported.

```yaml
# k8s/network-hardening.yaml — Fix ndots:5 + Zero-Trust NetworkPolicy
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: docs-viewer-netpol
  namespace: prod
spec:
  podSelector:
    matchLabels:
      app.kubernetes.io/name: docs-viewer
  policyTypes:
    - Ingress
    - Egress
  ingress:
    # ONLY allow traffic from the Ingress Controller namespace on port 8000
    - from:
        - namespaceSelector:
            matchLabels:
              kubernetes.io/metadata.name: ingress-nginx
      ports:
        - protocol: TCP
          port: 8000
  egress:
    # 1. Allow DNS lookups to kube-system CoreDNS
    - to:
        - namespaceSelector:
            matchLabels:
              kubernetes.io/metadata.name: kube-system
      ports:
        - protocol: UDP
          port: 53
        - protocol: TCP
          port: 53
    # 2. Allow Postgres access ONLY to the DB tier
    - to:
        - podSelector:
            matchLabels:
              app.kubernetes.io/name: postgres
      ports:
        - protocol: TCP
          port: 5432
```

### 14.2 `iptables` vs `IPVS` vs `eBPF (Cilium)` Comparison

| Data Plane Mode | Lookup Complexity | Connection Scale | Rollout / Failover Speed |
| :--- | :--- | :--- | :--- |
| **`iptables`** | $O(N)$ linear rule scan | Degrades > 5,000 Services | Slow full-table rewrite |
| **`IPVS`** | $O(1)$ kernel hash table | 50,000+ Services | Fast incremental updates |
| **`eBPF (Cilium)`** | $O(1)$ BPF map at `connect()` | 100,000+ Services, no NAT overhead | Instantaneous; enables L7 policies |

---

## 15. Stateful Workloads, Init Containers, Topology Spread & GPU Scheduling

### 15.1 Multi-AZ High Availability with `topologySpreadConstraints`

Even with `replicas: 3`, the Kubernetes scheduler might place all 3 Pods on **2 nodes in the same Availability Zone (`us-east-1a`)**. If that AZ loses power, your entire service goes down.

```yaml
# Add inside Pod spec (spec.template.spec)
topologySpreadConstraints:
  - maxSkew: 1
    topologyKey: topology.kubernetes.io/zone
    whenUnsatisfiable: DoNotSchedule
    labelSelector:
      matchLabels:
        app.kubernetes.io/name: docs-viewer
  - maxSkew: 1
    topologyKey: kubernetes.io/hostname
    whenUnsatisfiable: ScheduleAnyway
    labelSelector:
      matchLabels:
        app.kubernetes.io/name: docs-viewer
```

### 15.2 Init Containers & GPU Inference Pod Pattern

For AI/ML services (vLLM, PyTorch, HuggingFace models), **never bake 15 GB model weights into your Docker image** (slow pulls, registry limits). Instead:
1. Use an **`initContainer`** (or a `ReadWriteMany` PVC / S3 syncer) to download weights into an `emptyDir` or `PVC` before the main container boots.
2. Request `nvidia.com/gpu: 1` and tolerate GPU node taints (`nvidia.com/gpu=present:NoSchedule`).
3. Mount `/dev/shm` as an in-memory `emptyDir` so PyTorch IPC never hits the 64Mi default ceiling.

```yaml
# k8s/gpu-inference-pod.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: llm-inference
spec:
  replicas: 1
  template:
    metadata:
      labels:
        app: llm-inference
    spec:
      nodeSelector:
        accelerator: nvidia-l4
      tolerations:
        - key: "nvidia.com/gpu"
          operator: "Exists"
          effect: "NoSchedule"
      initContainers:
        - name: model-downloader
          image: amazon/aws-cli:2.17.0
          command:
            - sh
            - -c
            - |
              if [ ! -f /models/.ready ]; then
                aws s3 sync s3://my-ml-weights/llama-3-8b-awq /models/
                touch /models/.ready
              fi
          volumeMounts:
            - name: model-cache
              mountPath: /models
      containers:
        - name: vllm
          image: vllm/vllm-openai:v0.6.3
          args: ["--model", "/models", "--port", "8000", "--max-model-len", "8192"]
          resources:
            requests:
              cpu: "4"
              memory: "16Gi"
              nvidia.com/gpu: "1"
            limits:
              memory: "24Gi"
              nvidia.com/gpu: "1"
          volumeMounts:
            - name: model-cache
              mountPath: /models
            - name: dshm
              mountPath: /dev/shm
          startupProbe:
            httpGet: { path: /health, port: 8000 }
            periodSeconds: 5
            failureThreshold: 60  # Allow up to 5 minutes for GPU weight loading
      volumes:
        - name: model-cache
          persistentVolumeClaim:
            claimName: llm-weights-pvc
        - name: dshm
          emptyDir:
            medium: Memory
            sizeLimit: 4Gi
```

---

## 16. Production Observability: RED Metrics, Structured JSON Logs & OpenTelemetry

In Kubernetes, you cannot SSH into Pods to `tail -f` logs because Pods are ephemeral. Every production service must emit the **Three Pillars of Observability**:
1. **Metrics (Prometheus `/metrics`)**: Track the **RED** method — **R**ate (RPS), **E**rrors (5xx rate), **D**uration (p50/p95/p99 latency histograms).
2. **Logs (Structured JSON to `stdout`)**: Include `timestamp`, `level`, `trace_id`, `request_id`, `method`, `path`, `status_code`, and `duration_ms` on every line so Loki/Datadog/ELK can index them.
3. **Traces (OpenTelemetry OTLP)**: Propagate `traceparent` headers across FastAPI -> Postgres -> Redis -> LLM API so you can pinpoint which downstream hop caused a 4-second tail latency spike.

```python
"""
observability_middleware.py — Zero-dependency production RED metrics + structured JSON
logging middleware for FastAPI/ASGI services (compatible with Prometheus & Loki/ELK).
"""
from __future__ import annotations

import json
import time
import uuid
from collections import defaultdict
from dataclasses import dataclass, field
from typing import Callable

from fastapi import FastAPI, Request, Response
from fastapi.responses import PlainTextResponse


@dataclass
class MetricsRegistry:
    """In-process Prometheus text-format metrics registry (RED method)."""

    requests_total: dict[tuple[str, str, int], int] = field(default_factory=lambda: defaultdict(int))
    duration_sum_sec: dict[tuple[str, str], float] = field(default_factory=lambda: defaultdict(float))
    duration_count: dict[tuple[str, str], int] = field(default_factory=lambda: defaultdict(int))
    in_flight: int = 0

    def observe(self, method: str, path: str, status_code: int, elapsed_sec: float) -> None:
        self.requests_total[(method, path, status_code)] += 1
        self.duration_sum_sec[(method, path)] += elapsed_sec
        self.duration_count[(method, path)] += 1

    def render_prometheus(self) -> str:
        """Render metrics in Prometheus exposition format v0.0.4."""
        lines = [
            "# HELP http_requests_in_flight Current number of active HTTP requests.",
            "# TYPE http_requests_in_flight gauge",
            f"http_requests_in_flight {self.in_flight}",
            "# HELP http_requests_total Total HTTP requests processed.",
            "# TYPE http_requests_total counter",
        ]
        for (method, path, code), count in sorted(self.requests_total.items()):
            lines.append(
                f'http_requests_total{{method="{method}",path="{path}",status="{code}"}} {count}'
            )
        lines.extend([
            "# HELP http_request_duration_seconds_sum Total request duration in seconds.",
            "# TYPE http_request_duration_seconds_sum counter",
        ])
        for (method, path), total in sorted(self.duration_sum_sec.items()):
            lines.append(f'http_request_duration_seconds_sum{{method="{method}",path="{path}"}} {total:.6f}')
            lines.append(
                f'http_request_duration_seconds_count{{method="{method}",path="{path}"}} '
                f'{self.duration_count[(method, path)]}'
            )
        return "\n".join(lines) + "\n"


registry = MetricsRegistry()
app = FastAPI(title="Observable Production Service")


@app.middleware("http")
async def structured_logging_and_metrics(request: Request, call_next: Callable) -> Response:
    """Attach X-Request-ID, measure latency, update RED metrics, and emit JSON logs."""
    request_id = request.headers.get("X-Request-ID") or str(uuid.uuid4())
    start = time.perf_counter()
    registry.in_flight += 1
    status_code = 500
    try:
        response = await call_next(request)
        status_code = response.status_code
        response.headers["X-Request-ID"] = request_id
        return response
    finally:
        elapsed = time.perf_counter() - start
        registry.in_flight -= 1
        route_path = request.url.path
        if route_path != "/metrics":
            registry.observe(request.method, route_path, status_code, elapsed)
            log_event = {
                "ts": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
                "level": "ERROR" if status_code >= 500 else "INFO",
                "request_id": request_id,
                "method": request.method,
                "path": route_path,
                "status": status_code,
                "duration_ms": round(elapsed * 1000, 2),
            }
            print(json.dumps(log_event), flush=True)


@app.get("/metrics", response_class=PlainTextResponse)
async def prometheus_metrics() -> str:
    """Scrape endpoint for Prometheus / VictoriaMetrics."""
    return registry.render_prometheus()


@app.get("/api/ping")
async def ping() -> dict[str, str]:
    return {"status": "ok"}
```

---

## 17. Production CLI Cheat Sheet (`docker`, `kubectl`, `helm`, `trivy`, `cosign`)

| Tool | Task | Exact Command |
| :--- | :--- | :--- |
| **Docker** | Inspect image layers & sizes | `docker history --no-trunc docs-viewer:hardened` |
| **Docker** | Check live container CPU/RAM | `docker stats --no-stream` |
| **Docker** | Build multi-arch (`amd64`+`arm64`) | `docker buildx build --platform linux/amd64,linux/arm64 -t org/app:1.0 --push .` |
| **K8s** | Debug crashing Pod logs | `kubectl logs -n prod deploy/docs-viewer --previous --tail=100` |
| **K8s** | Inspect OOMKilled / probe events | `kubectl describe pod -n prod <pod-name>` |
| **K8s** | Ephemeral debug shell in distroless | `kubectl debug -it -n prod <pod-name> --image=busybox:1.36 --target=api` |
| **K8s** | Live Pod CPU/RAM consumption | `kubectl top pods -n prod --sort-by=memory` |
| **K8s** | Safe zero-downtime rollout restart | `kubectl rollout restart deploy/docs-viewer -n prod && kubectl rollout status deploy/docs-viewer -n prod` |
| **Helm** | Diff proposed upgrade vs live | `helm diff upgrade docs-viewer ./charts/docs-viewer -n prod -f values-prod.yaml` |
| **Helm** | Atomic install/upgrade | `helm upgrade --install docs-viewer ./charts/docs-viewer -n prod --atomic --timeout 5m` |
| **Trivy** | Scan image for HIGH/CRITICAL CVEs | `trivy image --severity HIGH,CRITICAL --ignore-unfixed ghcr.io/org/docs-viewer:1.4.2` |
| **Cosign** | Verify image signature | `cosign verify --certificate-identity-regexp=".*" --certificate-oidc-issuer="https://token.actions.githubusercontent.com" ghcr.io/org/docs-viewer@sha256:...` |

---

## 18. Comprehensive Multi-Environment Deployment Checklist

Before promoting any Python/AI service to production, verify every item below:

- [ ] **Container Image**: Multi-stage build, `uv sync --frozen --no-dev`, non-root `USER 10001:10001`, `PYTHONDONTWRITEBYTECODE=1`, pinned base image tag (no `:latest`).
- [ ] **Runtime Security**: `readOnlyRootFilesystem: true`, `allowPrivilegeEscalation: false`, `capabilities.drop: ["ALL"]`, `seccompProfile: RuntimeDefault`.
- [ ] **Signal Handling**: JSON exec-form `ENTRYPOINT`, `lifecycle.preStop` (`sleep 10`), `terminationGracePeriodSeconds: 45`.
- [ ] **Probes**: `startupProbe` for slow boots, `readinessProbe` for traffic gating, `livenessProbe` strictly for local event-loop health (zero external DB calls).
- [ ] **Resilience**: `PodDisruptionBudget` (`minAvailable` or `maxUnavailable`), `topologySpreadConstraints` across AZs, `HPA` with `scaleDown.stabilizationWindowSeconds: 300`.
- [ ] **Resource Sizing**: `requests.cpu` and `requests.memory` set accurately; `limits.memory` set to prevent node OOM; `limits.cpu` omitted (or sized generously) to avoid `cgroups v2` CFS throttling.
- [ ] **Supply Chain**: Trivy CVE scan passing, Cosign digest signature verified, Helm `--atomic` or ArgoCD GitOps sync enabled.

---

## 19. Progressive Delivery: Canary & Blue/Green Deployments with Argo Rollouts

Standard Kubernetes `RollingUpdate` replaces Pods all at once without inspecting error rates or latency. If a bad release passes `/health/ready` (`200 OK`) but throws `500 Internal Server Error` on `/api/checkout`, `RollingUpdate` will roll it out to **100% of users**.

**Progressive Delivery** solves this using **Argo Rollouts** (or Flagger) + **Prometheus AnalysisTemplates**:
1. Shift **5%** of traffic to the new Canary ReplicaSet.
2. Query Prometheus for 2 minutes: if `5xx rate < 1%` and `p99 < 250ms`, promote to **25% -> 50% -> 100%**.
3. If the error budget is breached, **automatically abort and route 100% back to Stable** in seconds.

```yaml
# k8s/argo-rollout-canary.yaml
apiVersion: argoproj.io/v1alpha1
kind: AnalysisTemplate
metadata:
  name: success-rate-check
spec:
  args:
    - name: service-name
  metrics:
    - name: http-5xx-rate
      interval: 30s
      count: 4
      # Fail if 5xx error ratio exceeds 1%
      successCondition: result[0] <= 0.01
      failureLimit: 1
      provider:
        prometheus:
          address: http://prometheus-operated.monitoring.svc:9090
          query: |
            sum(rate(http_requests_total{path!="/metrics",status=~"5.."}[1m]))
            /
            clamp_min(sum(rate(http_requests_total{path!="/metrics"}[1m])), 1)
---
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: docs-viewer
spec:
  replicas: 4
  revisionHistoryLimit: 3
  selector:
    matchLabels:
      app.kubernetes.io/name: docs-viewer
  template:
    metadata:
      labels:
        app.kubernetes.io/name: docs-viewer
    spec:
      containers:
        - name: api
          image: ghcr.io/org/docs-viewer:1.5.0
          ports:
            - containerPort: 8000
  strategy:
    canary:
      canaryService: docs-viewer-canary
      stableService: docs-viewer-stable
      steps:
        - setWeight: 10
        - pause: { duration: 2m }
        - analysis:
            templates:
              - templateName: success-rate-check
        - setWeight: 50
        - pause: { duration: 5m }
        - analysis:
            templates:
              - templateName: success-rate-check
```

### Deployment Strategy Comparison Table

| Strategy | Traffic Cutover | Blast Radius | Extra Infra Cost | Instant Rollback |
| :--- | :--- | :--- | :--- | :--- |
| **`RollingUpdate`** | Gradual Pod replacement | Medium–High (no metric gate) | Low (`maxSurge`) | Slow (re-roll old Pods) |
| **`Blue/Green`** | Instant Service selector flip | High (0% -> 100% at once) | **2x** (two full stacks) | **Instant** (flip selector back) |
| **`Canary` (Argo Rollouts)** | Weighted (`5% -> 25% -> 100%`) | **Minimal** (5% of users) | Low (+1–2 Canary Pods) | **Instant** (setWeight 0%) |

---

## 20. Secrets Management in Kubernetes (Why Base64 `Secret` Is NOT Encryption)

A common beginner mistake is committing `kind: Secret` YAML with `base64`-encoded API keys to Git. **Base64 is encoding, not encryption**—anyone with `cat` or `base64 -d` can read it!

### Production Secret Architecture Options

| Approach | How It Works | Git-Safe? | Dynamic Rotation? |
| :--- | :--- | :--- | :--- |
| **Plain K8s `Secret`** | Base64 in `etcd` (plaintext unless KMS at-rest enabled) | **NO** | Manual |
| **Bitnami SealedSecrets** | Encrypt locally with cluster public key (`kubeseal`) | **YES** | Manual re-seal |
| **External Secrets Operator (ESO)** | Syncs secrets from AWS Secrets Manager / GCP / Vault into K8s `Secret` | **YES** (only references) | **YES** (`refreshInterval: 1h`) |
| **CSI Secrets Store Driver** | Mounts Vault/AWS secrets directly as in-memory `tmpfs` files (never touches `etcd`) | **YES** | **YES** |

```yaml
# k8s/external-secret.yaml — Sync OpenAI & DB credentials from AWS Secrets Manager
apiVersion: external-secrets.io/v1beta1
kind: ExternalSecret
metadata:
  name: docs-viewer-secrets
  namespace: prod
spec:
  refreshInterval: 1h
  secretStoreRef:
    name: aws-secrets-manager
    kind: ClusterSecretStore
  target:
    name: docs-viewer-env-secrets
    creationPolicy: Owner
  data:
    - secretKey: DATABASE_URL
      remoteRef:
        key: prod/docs-viewer/db
        property: url
    - secretKey: OPENAI_API_KEY
      remoteRef:
        key: prod/docs-viewer/llm
        property: openai_key
```

---

## 21. Runnable Uvicorn Worker & Kubernetes Resource Sizing Calculator

Sizing Uvicorn `--workers`, `requests.memory`, `limits.memory`, and `HPA` replicas by guesswork causes either `OOMKilled (137)` or wasted cloud spend. Run this calculator before writing your `values-prod.yaml`.

```python
"""
uvicorn_worker_calc.py — Capacity planning calculator for Python FastAPI/Uvicorn
containers in Kubernetes (calculates workers, memory limits, and HPA replicas).
Usage: python uvicorn_worker_calc.py
"""
from __future__ import annotations

import math
from dataclasses import dataclass


@dataclass(frozen=True)
class WorkloadProfile:
    target_rps: float
    avg_latency_ms: float
    worker_base_rss_mb: float = 95.0       # FastAPI + Pydantic + SQLAlchemy baseline
    ml_model_rss_mb: float = 0.0           # Extra per-worker model weights (if not shared)
    peak_request_scratch_mb: float = 35.0  # Peak per-worker request buffer
    is_cpu_bound: bool = False             # True for ML/PDF parsing; False for async I/O
    pod_cpu_cores: float = 1.0
    safety_headroom: float = 1.35          # 35% memory safety margin against OOMKilled


@dataclass(frozen=True)
class SizingRecommendation:
    uvicorn_workers: int
    pod_memory_request_mi: int
    pod_memory_limit_mi: int
    pod_cpu_request_m: int
    min_replicas: int
    max_replicas: int
    estimated_pod_rps: float


def recommend_k8s_sizing(profile: WorkloadProfile) -> SizingRecommendation:
    """Compute Uvicorn worker count, memory/CPU requests, and HPA bounds."""
    if profile.is_cpu_bound:
        # CPU-bound workers should roughly match allocated cores
        workers = max(1, int(math.floor(profile.pod_cpu_cores)))
        # Little's Law approximation per CPU worker
        per_worker_rps = 1000.0 / max(profile.avg_latency_ms, 1.0)
    else:
        # Async I/O workers: 1-2 workers per core is optimal inside containers
        # (avoid 2*CPU+1 inside small pods to prevent memory bloat & CFS throttling)
        workers = max(1, min(4, int(math.ceil(profile.pod_cpu_cores * 2))))
        # Async worker can handle many concurrent I/O waits
        per_worker_rps = (1000.0 / max(profile.avg_latency_ms, 1.0)) * 25.0

    pod_rps = workers * per_worker_rps
    per_worker_mem = profile.worker_base_rss_mb + profile.ml_model_rss_mb + profile.peak_request_scratch_mb
    # Master process (~35MB) + workers
    raw_pod_mem = 35.0 + (workers * per_worker_mem)
    mem_request_mi = int(math.ceil(raw_pod_mem))
    mem_limit_mi = int(math.ceil(raw_pod_mem * profile.safety_headroom))

    # Minimum 2 replicas for HA across Availability Zones + PDB
    min_replicas = max(2, int(math.ceil(profile.target_rps / max(pod_rps * 0.7, 1.0))))
    max_replicas = max(min_replicas * 2, int(math.ceil((profile.target_rps * 3.0) / max(pod_rps * 0.7, 1.0))))

    return SizingRecommendation(
        uvicorn_workers=workers,
        pod_memory_request_mi=mem_request_mi,
        pod_memory_limit_mi=mem_limit_mi,
        pod_cpu_request_m=int(profile.pod_cpu_cores * 1000),
        min_replicas=min_replicas,
        max_replicas=max_replicas,
        estimated_pod_rps=round(pod_rps, 1),
    )


if __name__ == "__main__":
    scenarios = {
        "Async RAG API Gateway (I/O-bound)": WorkloadProfile(
            target_rps=300, avg_latency_ms=120, pod_cpu_cores=1.0, is_cpu_bound=False
        ),
        "Local Embedding / Reranker Service (CPU-bound)": WorkloadProfile(
            target_rps=40, avg_latency_ms=85, ml_model_rss_mb=420, pod_cpu_cores=2.0, is_cpu_bound=True
        ),
    }
    for name, prof in scenarios.items():
        rec = recommend_k8s_sizing(prof)
        print(f"\n=== {name} ===")
        print(f"  uvicorn --workers   : {rec.uvicorn_workers}")
        print(f"  Est. Pod Capacity   : {rec.estimated_pod_rps} RPS")
        print(f"  requests.cpu        : {rec.pod_cpu_request_m}m")
        print(f"  requests.memory     : {rec.pod_memory_request_mi}Mi")
        print(f"  limits.memory       : {rec.pod_memory_limit_mi}Mi (OOM-safe headroom)")
        print(f"  HPA min/maxReplicas : {rec.min_replicas} .. {rec.max_replicas}")
```

---

## 22. Post-Deploy Smoke Test & Latency SLA Gate (`smoke_test_runner.py`)

Run this script right after `helm upgrade --atomic` or ArgoCD sync to verify `/health/ready`, response schema, and p95 latency SLA before marking a CI/CD release green.

```python
"""
smoke_test_runner.py — Post-deploy verification gate for Kubernetes / Docker releases.
Verifies readiness, HTTP status codes, JSON payload invariants, and p95 latency SLA.
"""
from __future__ import annotations

import statistics
import time
import urllib.error
import urllib.request
from dataclasses import dataclass


@dataclass(frozen=True)
class SmokeConfig:
    base_url: str
    health_path: str = "/health/ready"
    probe_samples: int = 10
    max_p95_ms: float = 250.0
    timeout_sec: float = 3.0


def http_get(url: str, timeout_sec: float) -> tuple[int, float, str]:
    """Execute a GET request and return (status_code, elapsed_ms, body)."""
    start = time.perf_counter()
    req = urllib.request.Request(url, method="GET")
    try:
        with urllib.request.urlopen(req, timeout=timeout_sec) as resp:
            body = resp.read().decode("utf-8", errors="replace")
            elapsed_ms = (time.perf_counter() - start) * 1000.0
            return resp.status, elapsed_ms, body
    except urllib.error.HTTPError as exc:
        elapsed_ms = (time.perf_counter() - start) * 1000.0
        return exc.code, elapsed_ms, exc.read().decode("utf-8", errors="replace")


def run_smoke_suite(cfg: SmokeConfig) -> bool:
    """Run readiness check + latency SLA verification."""
    url = cfg.base_url.rstrip("/") + cfg.health_path
    latencies_ms: list[float] = []

    for idx in range(cfg.probe_samples):
        status_code, elapsed_ms, body = http_get(url, cfg.timeout_sec)
        latencies_ms.append(elapsed_ms)
        if status_code != 200:
            print(f"[FAIL] Sample {idx + 1}: HTTP {status_code} from {url} -> {body[:120]}")
            return False

    sorted_lat = sorted(latencies_ms)
    p95_idx = min(len(sorted_lat) - 1, int(0.95 * len(sorted_lat)))
    p95_ms = sorted_lat[p95_idx]
    mean_ms = statistics.mean(sorted_lat)

    print(f"[PASS] {cfg.probe_samples}/{cfg.probe_samples} HTTP 200 | mean={mean_ms:.1f}ms | p95={p95_ms:.1f}ms")
    if p95_ms > cfg.max_p95_ms:
        print(f"[FAIL] p95 latency {p95_ms:.1f}ms exceeded SLA {cfg.max_p95_ms:.1f}ms")
        return False
    return True


if __name__ == "__main__":
    # Example offline/local demonstration (replace with staging/prod URL in CI)
    cfg = SmokeConfig(base_url="http://127.0.0.1:8000", max_p95_ms=200.0)
    print(f"SmokeConfig ready for {cfg.base_url}{cfg.health_path} (SLA p95 <= {cfg.max_p95_ms}ms)")
```

---

## 23. Kubernetes RBAC Least-Privilege & Pod Security Standards (`restricted`)

By default, every Pod mounts a `ServiceAccount` token at `/var/run/secrets/kubernetes.io/serviceaccount/token`. If your app doesn't talk to the Kubernetes API, **disable automatic token mounting** (`automountServiceAccountToken: false`) so an SSRF or RCE vulnerability cannot steal cluster credentials.

### 23.1 Dedicated ServiceAccount + Minimal Role + RoleBinding

```yaml
# k8s/rbac.yaml — Least-privilege RBAC for a service that only reads its own ConfigMap
apiVersion: v1
kind: ServiceAccount
metadata:
  name: docs-viewer-sa
  namespace: prod
automountServiceAccountToken: false
---
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: docs-viewer-config-reader
  namespace: prod
rules:
  - apiGroups: [""]
    resources: ["configmaps"]
    resourceNames: ["docs-viewer-config"]  # Scope to exact resource name!
    verbs: ["get", "watch"]
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: docs-viewer-config-binding
  namespace: prod
subjects:
  - kind: ServiceAccount
    name: docs-viewer-sa
    namespace: prod
roleRef:
  kind: Role
  name: docs-viewer-config-reader
  apiGroup: rbac.authorization.k8s.io
```

### 23.2 Enforcing Pod Security Admission (`restricted` Profile)

```yaml
# Enforce Kubernetes Pod Security Standards at the namespace level
apiVersion: v1
kind: Namespace
metadata:
  name: prod
  labels:
    pod-security.kubernetes.io/enforce: restricted
    pod-security.kubernetes.io/enforce-version: latest
    pod-security.kubernetes.io/warn: restricted
```

| Pod Security Profile | What It Blocks | Required in `prod`? |
| :--- | :--- | :--- |
| **`privileged`** | Unrestricted (allows host root) | Never for app workloads |
| **`baseline`** | Blocks `hostNetwork`, `hostPID`, `privileged: true` | Minimum for system agents |
| **`restricted`** | Requires `runAsNonRoot: true`, `allowPrivilegeEscalation: false`, `drop: ["ALL"]`, `seccompProfile: RuntimeDefault` | **Mandatory for all app Pods** |

---

## 24. Event-Driven Autoscaling with KEDA (Queue-Depth Scaling for AI Workers)

Standard `HPA` scales on CPU/RAM. That fails for **async AI/LLM background workers** (Celery, BullMQ, Kafka, SQS) where a worker sits idle waiting on OpenAI/GPU HTTP responses (low CPU!) while 5,000 jobs pile up in the queue.

**KEDA** (Kubernetes Event-Driven Autoscaling) scales Pods from **0 to N** based on exact queue lag:

```yaml
# k8s/keda-scaledobject.yaml — Scale AI workers by Redis/SQS queue depth
apiVersion: keda.sh/v1alpha1
kind: ScaledObject
metadata:
  name: rag-ingestion-worker-scaler
  namespace: prod
spec:
  scaleTargetRef:
    name: rag-ingestion-worker
  pollingInterval: 15
  cooldownPeriod: 120
  minReplicaCount: 0   # Scale to ZERO when queue is empty (saves GPU/compute cost!)
  maxReplicaCount: 25
  triggers:
    - type: aws-sqs-queue
      metadata:
        queueURL: https://sqs.us-east-1.amazonaws.com/123456789012/rag-ingest-jobs
        queueLength: "10"  # Target 10 pending messages per worker Pod
        awsRegion: us-east-1
```

---

## 25. Disaster Recovery, Backups & Incident Runbook (RTO / RPO)

| Metric | Meaning | Typical Tier-1 SaaS Target | How to Achieve It |
| :--- | :--- | :--- | :--- |
| **RPO** (Recovery Point Objective) | Max acceptable data loss window | **< 5 minutes** | Continuous Postgres WAL archiving (pgBackRest / RDS PITR) + S3 versioning |
| **RTO** (Recovery Time Objective) | Max acceptable downtime to restore | **< 15 minutes** | IaC (Terraform) + GitOps (ArgoCD) + automated Velero cluster state backups |

### On-Call Incident Triage Playbook (First 5 Minutes)

```bash
# 1. Check overall Deployment rollout & Pod health
kubectl get deploy,pods -n prod -l app.kubernetes.io/name=docs-viewer

# 2. Check recent cluster events sorted by timestamp (catches OOMKilled, ImagePullBackOff, FailedScheduling)
kubectl get events -n prod --sort-by='.lastTimestamp' | tail -n 25

# 3. Inspect previous crashed container logs if CrashLoopBackOff
kubectl logs -n prod -l app.kubernetes.io/name=docs-viewer --previous --tail=200

# 4. Check node pressure (DiskPressure, MemoryPressure, PIDPressure)
kubectl describe nodes | grep -A 5 "Conditions:"

# 5. Immediate safe rollback if a bad deploy caused the outage
kubectl rollout undo deploy/docs-viewer -n prod
# OR with Helm:
helm rollback docs-viewer -n prod --wait
```

### Runnable Deployment Manifest & Image Tag Drift Checker (`gitops_drift_audit.py`)

```python
"""
gitops_drift_audit.py — Verifies that deployed image tags match pinned SemVer/SHA
conventions and that replica/PDB invariants hold before promoting to production.
"""
from __future__ import annotations

import re
from dataclasses import dataclass


@dataclass(frozen=True)
class ReleaseManifest:
    service: str
    environment: str
    image_ref: str
    replicas: int
    pdb_min_available: int
    has_canary_gate: bool


def validate_release(rel: ReleaseManifest) -> list[str]:
    """Return a list of policy violations for a proposed GitOps release."""
    errors: list[str] = []

    # 1. Enforce immutable SHA256 digest or strict SemVer tag in prod
    if rel.environment == "prod":
        is_digest = "@sha256:" in rel.image_ref
        is_semver = bool(re.search(r":v?\d+\.\d+\.\d+$", rel.image_ref))
        if not (is_digest or is_semver):
            errors.append(f"{rel.service}: prod image must use @sha256 digest or SemVer tag, got '{rel.image_ref}'")

    # 2. Enforce HA replicas >= 2 and PDB < replicas (otherwise node drain deadlocks!)
    if rel.environment == "prod" and rel.replicas < 2:
        errors.append(f"{rel.service}: prod requires replicas >= 2 for AZ high availability.")
    if rel.pdb_min_available >= rel.replicas:
        errors.append(
            f"{rel.service}: pdb_min_available ({rel.pdb_min_available}) >= replicas ({rel.replicas}) "
            "blocks Kubernetes node upgrades/drains!"
        )

    # 3. Recommend progressive delivery gate for prod
    if rel.environment == "prod" and not rel.has_canary_gate:
        errors.append(f"{rel.service}: prod release missing Canary/Prometheus error-budget gate.")

    return errors


if __name__ == "__main__":
    candidates = [
        ReleaseManifest("docs-viewer", "prod", "ghcr.io/org/docs-viewer@sha256:9f86d081", 4, 2, True),
        ReleaseManifest("docs-viewer", "prod", "ghcr.io/org/docs-viewer:latest", 2, 2, False),
    ]
    for item in candidates:
        issues = validate_release(item)
        status = "APPROVED" if not issues else f"BLOCKED ({len(issues)} issues)"
        print(f"{item.service} [{item.environment}] -> {status}")
        for issue in issues:
            print(f"  - {issue}")
```

---

## 26. Production-Like Local Stack with `docker-compose.yml`

Before pushing to Kubernetes, you can replicate the multi-service production topology (FastAPI + PostgreSQL + Redis + Prometheus) locally using **Docker Compose** with `healthcheck` dependency ordering (`condition: service_healthy`), memory limits, and named persistent volumes.

```yaml
# docker-compose.prod-sim.yml
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: app
      POSTGRES_PASSWORD: app_dev_password
      POSTGRES_DB: docs_db
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U app -d docs_db"]
      interval: 5s
      timeout: 3s
      retries: 5
    deploy:
      resources:
        limits:
          memory: 512M

  redis:
    image: redis:7.4-alpine
    command: ["redis-server", "--appendonly", "yes", "--maxmemory", "128mb", "--maxmemory-policy", "allkeys-lru"]
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s
      timeout: 3s
      retries: 5

  api:
    build:
      context: .
      dockerfile: docs_viewer/Dockerfile
    ports:
      - "8000:8000"
    environment:
      DATABASE_URL: postgresql+asyncpg://app:app_dev_password@postgres:5432/docs_db
      REDIS_URL: redis://redis:6379/0
      UVICORN_WORKERS: "2"
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy
    read_only: true
    tmpfs:
      - /tmp:rw,noexec,nosuid,size=64m
    cap_drop:
      - ALL
    security_opt:
      - no-new-privileges:true
    healthcheck:
      test: ["CMD", "python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health/ready')"]
      interval: 10s
      timeout: 3s
      retries: 3
      start_period: 15s
    deploy:
      resources:
        limits:
          memory: 512M
          cpus: "1.0"

  prometheus:
    image: prom/prometheus:v2.54.1
    ports:
      - "9090:9090"
    volumes:
      - ./monitoring/prometheus.yml:/etc/prometheus/prometheus.yml:ro
    depends_on:
      api:
        condition: service_healthy

volumes:
  pgdata:
```

### Key `prometheus.yml` Scrape Config

```yaml
# monitoring/prometheus.yml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

scrape_configs:
  - job_name: "docs-viewer-api"
    metrics_path: "/metrics"
    static_configs:
      - targets: ["api:8000"]
```

### Essential `docker compose` Lifecycle Commands

```bash
# Build with BuildKit and start the full stack in detached mode
DOCKER_BUILDKIT=1 docker compose -f docker-compose.prod-sim.yml up --build -d

# Wait until all services report healthy, then stream API logs
docker compose -f docker-compose.prod-sim.yml ps
docker compose -f docker-compose.prod-sim.yml logs -f api

# Clean teardown (add -v ONLY if you want to wipe Postgres data)
docker compose -f docker-compose.prod-sim.yml down
```

---

## 27. Module 37 Mastery Summary

You now understand the **entire vertical stack** of modern Python & AI deployment:
1. **Linux Kernel**: `cgroups v2` CPU quota throttling (`cpu.max`), `OOMKilled` (`137`), `PID 1` `SIGTERM` forwarding, and `systemd` socket activation.
2. **Container Engineering**: `overlay2` UnionFS layer caching, multi-stage `uv` builds with `--mount=type=cache`, non-root `USER 10001`, `CAP_DROP=ALL`, and read-only root filesystems.
3. **Kubernetes Production**: `startupProbe` / `readinessProbe` / `livenessProbe`, `preStop: sleep 10` for `EndpointSlice` propagation, `PodDisruptionBudget`, `HPA`, `KEDA`, `NetworkPolicy`, `ndots:5` DNS tuning, and GPU scheduling.
4. **Delivery & Security**: Helm `--atomic` rollbacks with `ConfigMap` checksum annotations, Argo Rollouts canary gates, External Secrets Operator, Trivy SARIF scanning, Cosign digest signing, and ArgoCD GitOps sync waves.
