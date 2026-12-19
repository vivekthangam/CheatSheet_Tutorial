| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 34: SQLite3 & SQLModel](34_sqlite3_and_sqlmodel.md) | [Module 36: TensorFlow, Keras & Stdlib Tools ➡️](36_tensorflow_keras_and_stdlib_tools.md) |
| :--- | :---: | ---: |

# ⚡ Module 35: Production ASGI Servers — `Uvicorn` & `Hypercorn`

> **What This Module Covers**: When you write a FastAPI app (`@app.get("/users")`), FastAPI itself **does not open a network port or parse raw TCP bytes**. You need an **ASGI Server** (`Uvicorn` or `Hypercorn`) to sit in front of your Python code, accept real network connections from browsers/clients, parse HTTP requests, and hand them to FastAPI.

---

## 📋 Table of Contents
1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers: Mapping to Java Servers](#2-for-java-developers-mapping-to-java-servers)
3. [Without ASGI Servers (Raw `asyncio.start_server`) vs With Uvicorn / Hypercorn](#2-without-asgi-servers-vs-with-uvicorn--hypercorn)
4. [ASGI 3.0 Specification & Lifespan Protocol Internals](#3-asgi-30-specification--lifespan-protocol-internals)
5. [`Uvicorn` Deep Dive: `uvloop`, `httptools`, Proxy Headers & Graceful Shutdown](#4-uvicorn-deep-dive)
6. [`Hypercorn` Deep Dive: HTTP/2 (`h2`), HTTP/3 (QUIC / `aioquic`) & Trio/Asyncio](#5-hypercorn-deep-dive)
7. [Gunicorn + Uvicorn Workers & Production Deployment Architecture](#6-gunicorn--uvicorn-workers--production-deployment)
8. [Performance & Feature Comparison](#7-performance--feature-comparison)
9. [Final Real-Time Project: Multi-Worker Production ASGI Deployment & TLS Benchmark Harness](#8-final-real-time-project)

---

## 1. Detailed Plain-English Explanation (Start Here!)

### Why Do We Need an ASGI Server?
Imagine a browser sends `GET /hello HTTP/1.1` to your server on port `8000`. Over the network, that is just raw bytes arriving on a TCP socket. Someone has to:
1. Listen on TCP port `8000` (and handle TLS/HTTPS encryption).
2. Read the raw bytes, parse the HTTP method, URL path, headers, and body.
3. Pass that structured request into your Python app (like FastAPI or Starlette).
4. Take your Python app's return value and turn it back into valid HTTP response bytes on the socket.

### What Every Term Means in Plain English
- **ASGI 3.0 (Asynchronous Server Gateway Interface)**: A simple, standard contract (a 3-argument async function `app(scope, receive, send)`) so **any** Python async web server can talk to **any** Python async web framework (FastAPI, Starlette, Litestar).
- **`Uvicorn`**: The fastest, most popular Python ASGI server for **HTTP/1.1 and WebSockets**. Under the hood, it gets its speed from two C/Cython libraries:
  - **`uvloop`**: Replaces Python's built-in `asyncio` event loop with a much faster C-based event loop built on `libuv` (the same C library that powers Node.js).
  - **`httptools`**: A C-based HTTP parser (based on Node's `llhttp`) that parses HTTP headers and bodies orders of magnitude faster than pure Python string splitting.
- **`Hypercorn`**: Another ASGI server that supports everything Uvicorn does **plus** modern protocols:
  - **HTTP/2 (`h2`)**: Lets a single TCP connection carry many parallel requests/responses at once (multiplexing) with compressed headers.
  - **HTTP/3 (QUIC / `aioquic`)**: Runs HTTP over **UDP** instead of TCP so dropped packets don't stall all streams on mobile/lossy networks.
- **`Gunicorn + UvicornWorker` (Pre-Fork Master)**: Because standard Python has the GIL (one CPU core per process), running a single `uvicorn` process only uses **1 CPU core**. **Gunicorn** acts as a **master process** that starts ("pre-forks") multiple `UvicornWorker` child processes (e.g., 4 workers on a 4-core server), monitors them, and restarts any worker that crashes.

---

## 2. For Java Developers: Mapping to Java Servers

Now that you know what each piece does in Python, here is how they map to Java:
- **ASGI 3.0** $\leftrightarrow$ Java's **Reactive Servlet / Netty `ChannelPipeline`** specification.
- **`Uvicorn`** (`uvloop` + `httptools`) $\leftrightarrow$ **Reactor Netty / Undertow** (single-threaded non-blocking event loop per process).
- **`Hypercorn`** (`h2` + `aioquic`) $\leftrightarrow$ **Jetty / Undertow** with full HTTP/1.1, HTTP/2, and HTTP/3 (QUIC) support.
- **`Gunicorn + UvicornWorker`** $\leftrightarrow$ Running multiple JVM worker processes behind a master process manager.

### Library Overview & Input/Output (I/O) Signatures

| Library / Server | Role | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`Uvicorn`** | Lightning-fast ASGI server (HTTP/1.1 + WebSockets) | ASGI callable (`app(scope, receive, send)`), `--host`, `--port`, `--workers`, TLS certs | Network socket I/O, HTTP/1.1 & WS frames, structured access/error logs |
| **`Hypercorn`** | Feature-complete ASGI server (HTTP/1.1, HTTP/2, HTTP/3 QUIC, WS) | ASGI callable, `hypercorn.Config` (TOML/CLI/Python), ALPN TLS certs, QUIC UDP bind | Multiplexed HTTP/2 streams, HTTP/3 QUIC datagrams, HTTP/1.1 & WS |
| **`Gunicorn`** (Process Manager) | Pre-fork UNIX master process manager for Python workers | `-w <workers>`, `-k uvicorn.workers.UvicornWorker`, `SIGTERM`/`SIGHUP` signals | Manages worker lifecycle, zero-downtime worker restarts, port binding |

### Java $\leftrightarrow$ Python Server Translation Table

| Java Ecosystem | Python Ecosystem | Notes |
| :--- | :--- | :--- |
| **Tomcat (NIO Connector)** | `Gunicorn` (sync `sync`/`gthread` workers) | Thread-per-request / bounded thread pool |
| **Reactor Netty (Spring WebFlux)** | `Uvicorn` (`uvloop` + `httptools`) | Single-threaded non-blocking event loop per process |
| **Undertow / Jetty (HTTP/2 + HTTP/3)** | `Hypercorn` (`h2` + `aioquic`) | Native HTTP/2 multiplexing & HTTP/3 QUIC |
| `ServletContextListener` | ASGI `lifespan` (`lifespan.startup` / `lifespan.shutdown`) | Initializes DB pools, ML models, and flushes buffers on shutdown |
| `X-Forwarded-For` (`RemoteIpValve`) | `--proxy-headers --forwarded-allow-ips="..."` | Trusts reverse proxy headers (NGINX/Envoy/ALB) |

---

## 2. Without ASGI Servers vs With Uvicorn / Hypercorn

### Without an ASGI Server (Raw `asyncio.start_server`)
Writing a raw TCP HTTP server with `asyncio` forces you to manually parse HTTP request lines, headers, `Content-Length` vs `Transfer-Encoding: chunked`, keep-alive pipelining, WebSocket handshakes, and TLS ALPN negotiation.

```python
import asyncio


async def handle_raw_http(reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
    """Fragile toy HTTP/1.1 handler: no chunked encoding, no keep-alive, no HTTP/2, no TLS."""
    request_line = await reader.readline()
    while True:
        header = await reader.readline()
        if header in (b"\r\n", b""):
            break

    body = b'{"status":"ok"}'
    response = (
        b"HTTP/1.1 200 OK\r\n"
        b"Content-Type: application/json\r\n"
        + f"Content-Length: {len(body)}\r\n\r\n".encode()
        + body
    )
    writer.write(response)
    await writer.drain()
    writer.close()
```

### With Uvicorn / Hypercorn
You write a clean async ASGI 3.0 application (or FastAPI/Starlette app), and the server handles `uvloop`, C-speed HTTP parsing, TLS, HTTP/2/3, keep-alive, and graceful `SIGTERM` draining.

---

## 3. ASGI 3.0 Specification & Lifespan Protocol Internals

Every ASGI 3.0 app (FastAPI, Starlette, Litestar) compiles down to **one async function**:

```python
async def app(scope: dict, receive: callable, send: callable) -> None:
    ...
```

- **`scope`**: Connection metadata (`{"type": "http" | "websocket" | "lifespan", "method": "GET", "path": "/health", "headers": [...]}`).
- **`receive()`**: `await receive()` yields inbound event dicts (`{"type": "http.request", "body": b"...", "more_body": False}`).
- **`send(event)`**: `await send({"type": "http.response.start", "status": 200, "headers": [...]})` followed by `http.response.body`.

### Raw ASGI 3.0 App with Lifespan Support

```python
"""Pure ASGI 3.0 application with HTTP + Lifespan startup/shutdown."""

from __future__ import annotations
import json


async def asgi_app(scope: dict, receive, send) -> None:
    if scope["type"] == "lifespan":
        while True:
            message = await receive()
            if message["type"] == "lifespan.startup":
                # Initialize DB pools, ML weights, HTTP clients here
                scope.setdefault("state", {})["db_ready"] = True
                await send({"type": "lifespan.startup.complete"})
            elif message["type"] == "lifespan.shutdown":
                # Close pools gracefully
                await send({"type": "lifespan.shutdown.complete"})
                return

    elif scope["type"] == "http":
        # Drain request body
        body_chunks = []
        while True:
            event = await receive()
            body_chunks.append(event.get("body", b""))
            if not event.get("more_body", False):
                break

        payload = json.dumps({
            "path": scope["path"],
            "method": scope["method"],
            "http_version": scope.get("http_version", "1.1"),
            "bytes_received": sum(len(c) for c in body_chunks),
        }).encode("utf-8")

        await send({
            "type": "http.response.start",
            "status": 200,
            "headers": [
                (b"content-type", b"application/json"),
                (b"content-length", str(len(payload)).encode("ascii")),
            ],
        })
        await send({
            "type": "http.response.body",
            "body": payload,
            "more_body": False,
        })
```

---

## 4. `Uvicorn` Deep Dive

Install:
```bash
pip install "uvicorn[standard]"
```
`[standard]` installs **`uvloop`** (Linux/macOS Cython wrapper around `libuv`, 2x–4x faster than stdlib `asyncio` selector loop) and **`httptools`** (Cython wrapper around Node.js's `llhttp` C parser, zero-copy header/body callbacks).

### Key Production Flags

| Flag | Purpose | Production Recommendation |
| :--- | :--- | :--- |
| `--loop uvloop` | Uses `libuv` epoll/kqueue event loop (auto-selected on Linux/macOS) | Always use `uvloop` on Linux containers |
| `--http httptools` | Uses C `llhttp` parser instead of pure-Python `h11` | Always use `httptools` in production |
| `--proxy-headers` | Parses `X-Forwarded-For` and `X-Forwarded-Proto` | Enable behind NGINX / ALB / Envoy |
| `--forwarded-allow-ips` | Comma-separated trusted proxy IPs (`*` only in isolated VPCs) | Set to VPC/LB CIDR or `127.0.0.1` |
| `--timeout-graceful-shutdown 30` | Waits up to 30s for in-flight requests to finish on `SIGTERM` | Match Kubernetes `terminationGracePeriodSeconds` |
| `--limit-concurrency 1000` | Returns `503 Service Unavailable` above 1,000 concurrent connections | Protects event loop from overload |
| `--backlog 2048` | TCP `listen()` SYN/accept queue size | Increase from default 2048 if traffic bursts |

---

## 5. `Hypercorn` Deep Dive

Install:
```bash
pip install "hypercorn[h3]"
```

### Why Choose `Hypercorn` Over `Uvicorn`?
1. **HTTP/2 (`h2`)**: Uvicorn does **not** support HTTP/2 natively (it expects NGINX/Envoy to terminate HTTP/2). Hypercorn speaks native HTTP/2 over TLS (ALPN `h2`) and cleartext (`h2c`).
2. **HTTP/3 (QUIC)**: With `aioquic`, Hypercorn serves HTTP/3 over UDP (`--quic-bind 0.0.0.0:443`).
3. **Sans-I/O Architecture**: Uses `h11` (HTTP/1.1), `h2` (HTTP/2), and `aioquic` (HTTP/3) state machines decoupled from `asyncio` or `trio`.

### Programmatic Hypercorn Config (`hypercorn_config.py`)

```python
import multiprocessing

bind = ["0.0.0.0:8443"]
quic_bind = ["0.0.0.0:8443"]  # HTTP/3 over UDP on same port
workers = multiprocessing.cpu_count()
worker_class = "uvloop"
certfile = "certs/server.crt"
keyfile = "certs/server.key"
alpn_protocols = ["h2", "http/1.1"]
graceful_timeout = 30.0
keep_alive_timeout = 65.0
```

Run:
```bash
hypercorn --config hypercorn_config.py app:app
```

---

## 6. Gunicorn + Uvicorn Workers & Production Deployment

Because Python has the **GIL** (one Python bytecode thread per process), a single Uvicorn process only saturates **1 CPU core**.
In production on Linux, you have two main multi-core patterns:

1. **Kubernetes Pod Scaling**: Run **1 Uvicorn worker per container** (`1 vCPU` Pod) and let Kubernetes HPA scale Pods horizontally.
2. **Single-VM / Multi-Core Container**: Run **Gunicorn** as the pre-fork master managing `N` `UvicornWorker` processes (or `uvicorn --workers N`).

```bash
# Gunicorn managing 4 async Uvicorn workers (Linux/macOS)
gunicorn app:asgi_app \
  --workers 4 \
  --worker-class uvicorn.workers.UvicornWorker \
  --bind 0.0.0.0:8000 \
  --graceful-timeout 30 \
  --keep-alive 65 \
  --access-logfile -
```

> **Note for Windows**: `gunicorn` and `uvloop` require POSIX (`fork()`, `epoll`/`kqueue`). On Windows, use `uvicorn app:app --workers 4` (which uses `multiprocessing.spawn`) or `hypercorn` with `--workers 4`.

---

## 7. Performance & Feature Comparison

| Feature / Metric | `Uvicorn` (`uvloop` + `httptools`) | `Hypercorn` (`uvloop` + `h2` + `aioquic`) | `Gunicorn` + `UvicornWorker` | Java Reactor Netty |
| :--- | :--- | :--- | :--- | :--- |
| **HTTP/1.1** | Yes (`httptools` C parser) | Yes (`h11` pure Python) | Yes | Yes |
| **HTTP/2** | No | **Yes (`h2` + ALPN)** | No | Yes |
| **HTTP/3 (QUIC)** | No | **Yes (`aioquic`)** | No | Experimental/Netty Incubator |
| **WebSockets** | Yes (`websockets` / `wsproto`) | Yes (`wsproto`) | Yes | Yes |
| **Process Model** | Single or `--workers N` | Single or `--workers N` | Pre-fork Master + N Workers | Single JVM, N EventLoop threads |
| **Raw JSON Throughput (1 core)** | ~28,000 – 45,000 req/s | ~18,000 – 28,000 req/s | ~26,000 – 42,000 req/s | ~60,000 – 110,000 req/s |

---

## 8. Final Real-Time Project

### Multi-Worker Production ASGI Deployment & TLS Benchmark Harness

This self-contained project provides:
1. A FastAPI/ASGI service (`asgi_service.py`) with lifespan resource tracking, graceful shutdown simulation, and protocol inspection (`/info`).
2. A benchmark harness (`benchmark_asgi.py`) using `httpx` (`http2=True`) to measure **p50 / p95 / p99 latency** and **requests/sec** against Uvicorn or Hypercorn.

Save as `asgi_benchmark_harness.py` and run:
```bash
pip install uvicorn hypercorn fastapi httpx[http2]
python asgi_benchmark_harness.py
```

```python
"""Multi-Worker Production ASGI Service & Async HTTP/1.1 vs HTTP/2 Benchmark Harness.

Run:
    pip install uvicorn fastapi httpx[http2]
    python asgi_benchmark_harness.py
"""

from __future__ import annotations

import asyncio
from contextlib import asynccontextmanager
import multiprocessing
import socket
import statistics
import time
from fastapi import FastAPI, Request
import httpx
import uvicorn


# ---------------------------------------------------------------------------
# 1. Production ASGI Application with Lifespan
# ---------------------------------------------------------------------------
@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.started_at = time.time()
    app.state.request_count = 0
    yield
    # Graceful cleanup hook runs on SIGTERM / SIGINT


app = FastAPI(title="Production ASGI Target", lifespan=lifespan)


@app.get("/health")
async def health(request: Request) -> dict:
    app.state.request_count += 1
    return {
        "status": "healthy",
        "http_version": request.scope.get("http_version", "1.1"),
        "client": request.client.host if request.client else None,
        "requests_served": app.state.request_count,
    }


# ---------------------------------------------------------------------------
# 2. Subprocess Server Launcher & Async Load Harness
# ---------------------------------------------------------------------------
def _free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        return int(s.getsockname()[1])


def _run_uvicorn(port: int) -> None:
    uvicorn.run(
        app,
        host="127.0.0.1",
        port=port,
        log_level="warning",
        timeout_graceful_shutdown=5,
    )


async def run_benchmark(base_url: str, total_requests: int = 500, concurrency: int = 25) -> None:
    sem = asyncio.Semaphore(concurrency)
    latencies_ms: list[float] = []

    async with httpx.AsyncClient(base_url=base_url, timeout=10.0) as client:
        # Warm-up
        for _ in range(10):
            await client.get("/health")

        async def _one_request() -> None:
            async with sem:
                t0 = time.perf_counter()
                resp = await client.get("/health")
                resp.raise_for_status()
                latencies_ms.append((time.perf_counter() - t0) * 1000.0)

        t_start = time.perf_counter()
        await asyncio.gather(*(_one_request() for _ in range(total_requests)))
        total_sec = time.perf_counter() - t_start

    latencies_ms.sort()
    p50 = statistics.median(latencies_ms)
    p95 = latencies_ms[int(0.95 * len(latencies_ms)) - 1]
    p99 = latencies_ms[int(0.99 * len(latencies_ms)) - 1]
    rps = total_requests / total_sec

    print(f"Benchmark Results ({total_requests} reqs, concurrency={concurrency}):")
    print(f"  Throughput : {rps:,.1f} req/s")
    print(f"  p50 Latency: {p50:.2f} ms")
    print(f"  p95 Latency: {p95:.2f} ms")
    print(f"  p99 Latency: {p99:.2f} ms")


def main() -> None:
    port = _free_port()
    proc = multiprocessing.Process(target=_run_uvicorn, args=(port,), daemon=True)
    proc.start()

    try:
        # Wait briefly for socket bind
        time.sleep(1.2)
        asyncio.run(run_benchmark(f"http://127.0.0.1:{port}"))
    finally:
        proc.terminate()
        proc.join(timeout=5)


if __name__ == "__main__":
    main()
```


---

## Deep Technical Internals: ASGI 3.0, `uvloop`, `llhttp`, `h2` & `aioquic`

### 1. The ASGI 3.0 State Machine (`scope`, `receive`, `send`)

ASGI 3.0 replaces WSGI's synchronous `environ, start_response` with a single asynchronous coroutine:
`async def app(scope: dict, receive: Callable, send: Callable) -> None`

```mermaid
sequenceDiagram
    participant Server as Server (Uvicorn / Hypercorn)
    participant App as ASGI App (FastAPI / Starlette)

    Note over Server: 1. Parse HTTP headers (llhttp / h2 / aioquic)
    Server->>App: 2. Build scope dict -> await app(scope, receive, send)
    App->>Server: 3. await receive()
    Server-->>App: {"type": "http.request", "more_body": ...}
    App->>Server: 4. await send({"type": "http.response.start", "status": 200, ...})
    App->>Server: 5. await send({"type": "http.response.body", "body": b"...", "more_body": false})
    Note over Server,App: 6. On client disconnect / close
    Server-->>App: {"type": "http.disconnect"} (Cleanup / cancel background tasks)
```

Three protocol scopes exist in ASGI 3.0:
- **`scope["type"] == "http"`**: Keys include `asgi`, `http_version` (`"1.1"`, `"2"`, `"3"`), `method`, `scheme`, `path`, `raw_path`, `query_string`, `headers` (`list[tuple[bytes, bytes]]`), `client`, `server`.
- **`scope["type"] == "websocket"`**: `websocket.connect` -> `websocket.accept` / `websocket.close` -> `websocket.receive` / `websocket.send` -> `websocket.disconnect`.
- **`scope["type"] == "lifespan"`**: Runs **once** at server startup/shutdown (`lifespan.startup` -> `lifespan.startup.complete` / `lifespan.startup.failed`; `lifespan.shutdown` -> `lifespan.shutdown.complete`).

---

### 2. `uvloop` (`libuv` + Cython) vs Stdlib `asyncio.SelectorEventLoop`

| Layer | Stdlib `asyncio` | `uvloop` | Performance Impact |
| :--- | :--- | :--- | :--- |
| I/O Multiplexer | Python `selectors` (`epoll`/`kqueue`/`IOCP`) | C `libuv` event loop (`uv_poll_t`, `uv_tcp_t`) | Eliminates Python-to-C syscall wrapper overhead |
| Callbacks & Timers | Python `Handle` / `TimerHandle` objects + `heapq` | Cython `cdef class` structs + C `libuv` min-heap | Zero Python heap allocation per timer/callback |
| Transport / Protocol | Python `SocketTransport` (`sock.recv()` copies) | `libuv` buffer allocation + Cython `data_received` | **2×–4× higher req/s** and tighter p99 tail latency |
| `httptools` (`llhttp`) | `h11` (pure Python state machine) | C `llhttp` (Node.js's HTTP/1.1 parser) via Cython | Zero-copy header slicing; immune to Python regex/split bottlenecks |

---

### 3. `Hypercorn` `h2` (HTTP/2) & `aioquic` (HTTP/3 QUIC) Internals

1. **HTTP/2 (`h2` library)**:
   - **Single TCP Connection, Multiplexed Streams**: Browsers open 1 TCP connection and multiplex dozens of concurrent `stream_id`s (odd integers `1, 3, 5...`).
   - **HPACK Header Compression**: Maintains dynamic encoder/decoder tables per connection so repeated headers (`Authorization`, `User-Agent`, `Cookie`) are transmitted as 1–2 byte integer indices.
   - **Flow-Control Windows**: Both connection-level and per-stream `SETTINGS_INITIAL_WINDOW_SIZE` (default 65,535 bytes) prevent a fast sender from overwhelming a slow ASGI consumer. `Hypercorn` sends `WINDOW_UPDATE` frames only after the ASGI app consumes body chunks via `receive()`.

2. **HTTP/3 (`aioquic` over UDP)**:
   - **Eliminates TCP Head-of-Line (HoL) Blocking**: In HTTP/2, losing 1 TCP packet stalls *all* multiplexed streams on that connection until TCP retransmits. In HTTP/3 (QUIC), each stream is independent over UDP—packet loss on stream 3 does not stall stream 5.
   - **0-RTT / 1-RTT Handshake**: Combines TLS 1.3 + transport handshake into 1 RTT (0-RTT for resumed sessions).
   - **Discovery**: Advertised by Hypercorn via the `Alt-Svc: h3=":443"; ma=86400` HTTP/2 response header.

---

### 4. Gunicorn Pre-Fork Process Model & Zero-Downtime Signal Choreography

`uvicorn` alone runs a **single** Python process (bound to 1 CPU core due to the GIL). In multi-core Linux deployments without Kubernetes horizontal pod autoscaling, Gunicorn acts as the master process supervisor managing `N` `uvicorn.workers.UvicornWorker` processes:

```mermaid
 flowchart LR
    classDef master fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef worker fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef sig fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7

    M["Gunicorn Master PID (runs as root/service user, owns listening socket fd 3)"]:::master
    W1["Worker 1 (forked child, UvicornWorker + uvloop + ASGI app)"]:::worker
    W2["Worker 2 (forked child, UvicornWorker + uvloop + ASGI app)"]:::worker
    WN["Worker N (...)"]:::worker

    M --> W1
    M --> W2
    M --> WN

    SIG1["SIGTTIN / SIGTTOU: Scale workers +1 / -1 without dropping connections"]:::sig --> M
    SIG2["SIGHUP: Graceful zero-downtime reload (spawn new workers, drain old)"]:::sig --> M
    SIG3["SIGTERM / SIGINT: Graceful shutdown (wait graceful_timeout, then SIGKILL)"]:::sig --> M
```

---

### 5. Reverse Proxy `X-Forwarded-*` Trust Boundaries

When Uvicorn/Hypercorn sits behind Nginx, Envoy, or AWS ALB, the TCP peer IP (`scope["client"]`) is the **proxy's IP**, not the end user's IP.
- **`--proxy-headers` (enabled by default in Uvicorn!)**: Reads `X-Forwarded-For` and `X-Forwarded-Proto`.
- **The Spoofing Trap**: If `--forwarded-allow-ips="*"` is set and your ASGI port is reachable directly (or via an untrusted hop), any attacker can spoof `X-Forwarded-For: 127.0.0.1` to bypass IP rate-limiters or `X-Forwarded-Proto: https` to bypass HTTPS redirects!
- **Production Rule**: Set `--forwarded-allow-ips="10.0.0.0/8,172.16.0.0/12"` (your exact VPC/ingress CIDR) or `127.0.0.1` if Nginx runs on localhost.

---

### 6. Complete CLI & Configuration Reference Tables

#### Uvicorn Production Flags
| Flag / Option | Default | Production Guidance |
| :--- | :--- | :--- |
| `--workers N` | `1` | Set to `1` per container in Kubernetes (scale pods horizontally), or `CPU_CORES` on bare metal/VM. |
| `--loop auto\|uvloop\|asyncio` | `auto` | `auto` picks `uvloop` on Linux/macOS if installed, `asyncio` on Windows. |
| `--http auto\|httptools\|h11` | `auto` | `auto` picks C `httptools` (`llhttp`) if installed. |
| `--limit-concurrency N` | `None` | Returns **HTTP 503** immediately when active requests exceed `N` (prevents OOM/queue collapse). |
| `--limit-max-requests N` | `None` | Restarts worker after `N` requests to mitigate C-extension/ML memory leaks. |
| `--timeout-keep-alive S` | `5` | **Set higher than upstream ALB/Nginx idle timeout** (e.g., `65`s if ALB is `60`s) to prevent 502 race! |
| `--timeout-graceful-shutdown S` | `None` | Max seconds to wait for in-flight requests on `SIGTERM` before force-closing. |
| `--backlog N` | `2048` | Kernel `listen()` SYN/accept queue size. |
| `--proxy-headers` / `--forwarded-allow-ips` | `True` / `"127.0.0.1"` | Restrict `--forwarded-allow-ips` to trusted proxy CIDRs. |

#### Hypercorn Key Configuration Options (`hypercorn.config.Config`)
| Option | Default | Technical Effect |
| :--- | :--- | :--- |
| `bind` | `["127.0.0.1:8000"]` | List of TCP or Unix sockets (`"unix:/run/app.sock"`). |
| `quic_bind` | `[]` | UDP socket list for HTTP/3 (`aioquic`), e.g. `["0.0.0.0:443"]`. |
| `alpn_protocols` | `["h2", "http/1.1"]` | TLS ALPN negotiation order; include `"h3"` for QUIC. |
| `h2_max_concurrent_streams` | `100` | Max multiplexed HTTP/2 streams per TCP connection. |
| `h2_max_inbound_frame_size` | `16384` | Max HTTP/2 frame payload size (bytes). |
| `keep_alive_timeout` | `5.0` | Seconds to keep idle HTTP/1.1 or HTTP/2 connections open. |
| `graceful_timeout` | `3.0` | Seconds to wait for in-flight ASGI tasks during `SIGTERM`. |

---

## Production War Room RCAs (Real-World Incidents)

### RCA 1: Intermittent `502 Bad Gateway` Behind AWS ALB / Nginx
- **Symptom**: Under steady traffic, 0.2% of requests returned `502 Bad Gateway` from AWS ALB / Nginx with `"upstream prematurely closed connection"`.
- **Root Cause**: Uvicorn's default `--timeout-keep-alive` is **5 seconds**, while AWS ALB's default idle timeout is **60 seconds**. At `t = 5.000s`, Uvicorn closed the idle TCP connection at the exact millisecond ALB reused it for a new request.
- **Fix**: Set `--timeout-keep-alive 65` on Uvicorn (always `upstream_idle_timeout + 5s`).
- **Verification**: `502` rate dropped to `0.00%` over 72 hours of production traffic.

### RCA 2: Pod Killed Mid-Request During Kubernetes Rolling Deploy (`SIGTERM` -> `SIGKILL`)
- **Symptom**: In-flight file uploads and SSE streams failed with `504` / connection reset during every rolling deployment.
- **Root Cause**: Uvicorn had no `--timeout-graceful-shutdown`, and Kubernetes `terminationGracePeriodSeconds` was 30s, while `preStop` hook was missing (kube-proxy still routed new packets for 2–3s after `SIGTERM`).
- **Fix**: Added a `preStop: sleep 5` hook, set `--timeout-graceful-shutdown 20`, and set `terminationGracePeriodSeconds: 30`.
- **Verification**: Zero dropped requests across 10 consecutive rolling deployments.

### RCA 3: Event Loop Starvation Causing Health Check Failures (`/health` 504s)
- **Symptom**: Readiness probes (`/health`) timed out when a single endpoint processed a 50 MB CSV upload.
- **Root Cause**: An `async def upload()` route ran `pandas.read_csv()` synchronously on the `uvloop` thread, blocking the entire event loop for 4 seconds—so `/health` could not even be scheduled.
- **Fix**: Offloaded CPU/sync work to `asyncio.to_thread()` (or `starlette.concurrency.run_in_threadpool`), and added `--limit-concurrency 200` for backpressure.
- **Verification**: `/health` p99 remained `< 3 ms` during concurrent 50 MB uploads.

### RCA 4: IP Rate-Limiter Bypassed via Spoofed `X-Forwarded-For` Header
- **Symptom**: An attacker bypassed per-IP rate limiting by sending `X-Forwarded-For: 1.2.3.4` with a random IP on every request.
- **Root Cause**: Uvicorn was launched with `--forwarded-allow-ips="*"`, causing `ProxyHeadersMiddleware` to blindly trust client-supplied `X-Forwarded-For` headers.
- **Fix**: Restricted `--forwarded-allow-ips` to the exact internal ingress subnet (`10.24.0.0/16`) and configured Nginx to overwrite (not append) `X-Real-IP`.
- **Verification**: Spoofed headers were ignored; rate limiter enforced limits on true client IP.

### RCA 5: Worker Memory Leak OOMKill in Long-Running ML Inference API
- **Symptom**: Gunicorn `UvicornWorker` processes grew from 400 MB to 3.2 GB over 48 hours until `OOMKilled`.
- **Root Cause**: Native C-library allocator fragmentation in an image-processing dependency slowly leaked RSS across requests.
- **Fix**: Configured Gunicorn `max_requests = 5000` and `max_requests_jitter = 500` so workers recycle gracefully one at a time without thundering-herd restarts.
- **Verification**: Worker RSS oscillated stably between 400 MB and 650 MB indefinitely.

### RCA 6: HTTP/2 Flow-Control Stall on Large Streaming Uploads in Hypercorn
- **Symptom**: Large 200 MB streaming uploads stalled partway through over HTTP/2 (`Hypercorn`) while HTTP/1.1 succeeded.
- **Root Cause**: The ASGI app buffered chunks in an internal queue without calling `await receive()` promptly, starving `h2` `WINDOW_UPDATE` frames and exhausting the 64 KB stream window.
- **Fix**: Streamed chunks directly to disk/S3 inside the `async for chunk in receive()` loop with bounded `asyncio.Queue(maxsize=8)` backpressure.
- **Verification**: 500 MB HTTP/2 uploads streamed at full wire speed in constant 16 MB RAM.


---

## 16 Technical Deep-Dive Scenarios (Runnable Reference Code)

### Scenario 1: Raw ASGI 3.0 Application (HTTP + Lifespan State Machine, Zero Frameworks)

Writing a pure ASGI 3.0 callable reveals the exact `scope` / `receive` / `send` contract that FastAPI, Starlette, and Litestar sit on top of.

```python
import json
from collections.abc import Awaitable, Callable
from typing import Any

Scope = dict[str, Any]
Receive = Callable[[], Awaitable[dict[str, Any]]]
Send = Callable[[dict[str, Any]], Awaitable[None]]


async def raw_asgi_app(scope: Scope, receive: Receive, send: Send) -> None:
    if scope["type"] == "lifespan":
        while True:
            event = await receive()
            if event["type"] == "lifespan.startup":
                # Initialize DB pools / ML models in scope["state"]
                scope.setdefault("state", {})["ready"] = True
                await send({"type": "lifespan.startup.complete"})
            elif event["type"] == "lifespan.shutdown":
                await send({"type": "lifespan.shutdown.complete"})
                return

    elif scope["type"] == "http":
        # Drain request body chunks until more_body is False
        chunks: list[bytes] = []
        while True:
            msg = await receive()
            if msg["type"] == "http.disconnect":
                return
            chunks.append(msg.get("body", b""))
            if not msg.get("more_body", False):
                break

        payload = json.dumps({
            "method": scope["method"],
            "path": scope["path"],
            "http_version": scope["http_version"],
            "body_bytes": sum(len(c) for c in chunks),
        }).encode("utf-8")

        await send({
            "type": "http.response.start",
            "status": 200,
            "headers": [
                (b"content-type", b"application/json"),
                (b"content-length", str(len(payload)).encode("ascii")),
            ],
        })
        await send({"type": "http.response.body", "body": payload, "more_body": False})
```

---

### Scenario 2: ASGI WebSocket Echo & Heartbeat State Machine

```python
import asyncio
from typing import Any


async def ws_asgi_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "websocket":
        return

    connect_msg = await receive()
    if connect_msg["type"] != "websocket.connect":
        return

    await send({"type": "websocket.accept"})

    try:
        while True:
            msg = await asyncio.wait_for(receive(), timeout=30.0)
            if msg["type"] == "websocket.disconnect":
                break
            if msg["type"] == "websocket.receive":
                text = msg.get("text")
                if text is not None:
                    await send({"type": "websocket.send", "text": f"echo:{text}"})
    except asyncio.TimeoutError:
        await send({"type": "websocket.close", "code": 1001, "reason": "idle timeout"})
```

---

### Scenario 3: `httptools` (`llhttp` C Parser) Zero-Copy Request Parsing Demo

See how Uvicorn's `httptools` protocol parses raw TCP bytes into HTTP method, URL, and headers in C.

```python
try:
    import httptools
except ImportError:
    httptools = None


class _HTTPCollector:
    def __init__(self) -> None:
        self.url: bytes = b""
        self.headers: list[tuple[bytes, bytes]] = []
        self.body: bytearray = bytearray()

    def on_url(self, url: bytes) -> None:
        self.url = url

    def on_header(self, name: bytes, value: bytes) -> None:
        self.headers.append((name, value))

    def on_body(self, body: bytes) -> None:
        self.body.extend(body)


if __name__ == "__main__" and httptools is not None:
    collector = _HTTPCollector()
    parser = httptools.HttpRequestParser(collector)
    raw_req = b"POST /v1/predict HTTP/1.1\r\nHost: api.local\r\nContent-Length: 9\r\n\r\n{\"x\":123}"
    parser.feed_data(raw_req)
    print("Method:", parser.get_method(), "URL:", collector.url, "Body:", bytes(collector.body))
```

---

### Scenario 4: `uvloop` vs Stdlib `asyncio` Timer/Echo Microbenchmark

```python
import asyncio
import time


async def _ping_pong_tasks(n: int = 10_000) -> float:
    t0 = time.perf_counter()

    async def _noop() -> None:
        await asyncio.sleep(0)

    await asyncio.gather(*(_noop() for _ in range(n)))
    return time.perf_counter() - t0


if __name__ == "__main__":
    print(f"Stdlib asyncio: {asyncio.run(_ping_pong_tasks()):.4f}s")
    try:
        import uvloop

        with asyncio.Runner(loop_factory=uvloop.new_event_loop) as runner:
            print(f"uvloop        : {runner.run(_ping_pong_tasks()):.4f}s")
    except ImportError:
        print("uvloop not installed (Linux/macOS only)")
```

---

### Scenario 5: Hypercorn Programmatic HTTP/2 (`h2`) & HTTP/3 (`aioquic`) Configuration

```python
from hypercorn.config import Config


def build_hypercorn_prod_config(
    certfile: str = "/etc/certs/fullchain.pem",
    keyfile: str = "/etc/certs/privkey.pem",
) -> Config:
    cfg = Config()
    cfg.bind = ["0.0.0.0:443"]
    # Enable HTTP/3 over UDP (requires aioquic)
    cfg.quic_bind = ["0.0.0.0:443"]
    cfg.certfile = certfile
    cfg.keyfile = keyfile
    cfg.alpn_protocols = ["h3", "h2", "http/1.1"]

    # HTTP/2 tuning
    cfg.h2_max_concurrent_streams = 200
    cfg.h2_max_inbound_frame_size = 32_768

    # Keep-alive & graceful shutdown
    cfg.keep_alive_timeout = 65.0
    cfg.graceful_timeout = 20.0
    cfg.backlog = 2048
    return cfg
```

---

### Scenario 6: Gunicorn `gunicorn.conf.py` with `UvicornWorker` & Lifecycle Hooks

```python
# gunicorn.conf.py — Production Pre-Fork ASGI Configuration
import multiprocessing

bind = "0.0.0.0:8000"
worker_class = "uvicorn.workers.UvicornWorker"
workers = max(2, multiprocessing.cpu_count())

# Mitigate native memory leaks by recycling workers gracefully
max_requests = 10_000
max_requests_jitter = 1_000

# Align with upstream ALB/Nginx idle timeout (60s)
keepalive = 65
graceful_timeout = 25
timeout = 30
backlog = 2048


def post_fork(server, worker) -> None:
    server.log.info("Worker spawned (pid=%s)", worker.pid)


def worker_exit(server, worker) -> None:
    server.log.info("Worker exited cleanly (pid=%s)", worker.pid)
```

---

### Scenario 7: ASGI Middleware Enforcing Trusted `X-Forwarded-For` Boundaries

Never blindly trust `X-Forwarded-For` from the internet; only honor it when the direct TCP peer (`scope["client"][0]`) belongs to a trusted CIDR.

```python
import ipaddress
from typing import Any


class TrustedProxyMiddleware:
    def __init__(self, app: Any, trusted_cidrs: list[str]) -> None:
        self.app = app
        self.networks = [ipaddress.ip_network(c) for c in trusted_cidrs]

    def _is_trusted(self, peer_ip: str) -> bool:
        try:
            addr = ipaddress.ip_address(peer_ip)
            return any(addr in net for net in self.networks)
        except ValueError:
            return False

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] in {"http", "websocket"} and scope.get("client"):
            peer_ip, peer_port = scope["client"]
            if self._is_trusted(peer_ip):
                headers = dict(scope.get("headers", []))
                xff = headers.get(b"x-forwarded-for")
                if xff:
                    real_ip = xff.decode("latin1").split(",")[0].strip()
                    scope["client"] = (real_ip, peer_port)
        await self.app(scope, receive, send)
```

---

### Scenario 8: Server-Sent Events (SSE) Streaming with Client Disconnect Detection

```python
import asyncio
from typing import Any


async def sse_asgi_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "http":
        return

    await send({
        "type": "http.response.start",
        "status": 200,
        "headers": [
            (b"content-type", b"text/event-stream"),
            (b"cache-control", b"no-cache"),
            (b"x-accel-buffering", b"no"),  # Disable Nginx response buffering!
        ],
    })

    # Watch for http.disconnect concurrently so we stop generating events immediately
    disconnected = asyncio.Event()

    async def _watch_disconnect() -> None:
        while True:
            msg = await receive()
            if msg["type"] == "http.disconnect":
                disconnected.set()
                return

    watcher = asyncio.create_task(_watch_disconnect())
    try:
        seq = 0
        while not disconnected.is_set() and seq < 5:
            chunk = f"id: {seq}\ndata: {{\"tick\": {seq}}}\n\n".encode("utf-8")
            await send({"type": "http.response.body", "body": chunk, "more_body": True})
            seq += 1
            await asyncio.sleep(0.5)
        await send({"type": "http.response.body", "body": b"", "more_body": False})
    finally:
        watcher.cancel()
```

---

### Scenario 9: Programmatic `uvicorn.Server` with Custom Signal & Shutdown Drain

Useful when embedding an ASGI health/metrics server inside a larger worker process.

```python
import asyncio
import uvicorn


async def simple_app(scope, receive, send) -> None:
    if scope["type"] == "http":
        await send({"type": "http.response.start", "status": 200, "headers": [(b"content-type", b"text/plain")]})
        await send({"type": "http.response.body", "body": b"ok", "more_body": False})


async def run_embedded_server() -> None:
    config = uvicorn.Config(
        simple_app,
        host="127.0.0.1",
        port=0,
        log_level="warning",
        timeout_graceful_shutdown=5,
    )
    server = uvicorn.Server(config)
    task = asyncio.create_task(server.serve())
    await asyncio.sleep(0.2)
    server.should_exit = True
    await task
```

---

### Scenario 10: Offloading Blocking Sync/CPU Work from `uvloop` (`asyncio.to_thread`)

```python
import asyncio
import hashlib


def _heavy_pbkdf2(password: str, salt: bytes) -> str:
    return hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 200_000).hex()


async def hash_password_nonblocking(password: str, salt: bytes) -> str:
    # Runs in the default ThreadPoolExecutor so the ASGI event loop stays responsive
    return await asyncio.to_thread(_heavy_pbkdf2, password, salt)
```

---

### Scenario 11: Event-Loop Lag Detector (Detecting Blocked `uvloop` in Production)

Measure how long `asyncio.sleep(0.05)` *actually* takes; any excess over 50 ms is event-loop starvation!

```python
import asyncio
import time


async def monitor_event_loop_lag(interval_s: float = 0.05, warn_ms: float = 20.0) -> None:
    while True:
        t0 = time.perf_counter()
        await asyncio.sleep(interval_s)
        lag_ms = (time.perf_counter() - t0 - interval_s) * 1000.0
        if lag_ms > warn_ms:
            print(f"[ALERT] Event loop lag detected: {lag_ms:.1f} ms")
```

---

### Scenario 12: `--limit-concurrency` Shedding Load with HTTP `503`

```python
import uvicorn


def run_with_backpressure() -> None:
    # If >100 requests are concurrently in flight, Uvicorn immediately returns 503 Service Unavailable
    # instead of letting the asyncio task queue grow until OOM.
    uvicorn.run(
        "app:app",
        host="0.0.0.0",
        port=8000,
        limit_concurrency=100,
        backlog=512,
        timeout_keep_alive=65,
    )
```

---

### Scenario 13: Unix Domain Socket (UDS) Binding Behind Local Nginx

Binding Uvicorn/Hypercorn to a Unix socket (`--uds /run/uvicorn.sock`) bypasses the TCP loopback stack, saving ~10–15% CPU on high-RPS local proxy hops.

```python
import uvicorn


def run_on_unix_socket() -> None:
    uvicorn.run(
        "app:app",
        uds="/run/uvicorn/app.sock",
        proxy_headers=True,
        forwarded_allow_ips="127.0.0.1",
    )
```

---

### Scenario 14: Structured JSON Access Logging Middleware (Replacing Slow Default Formatter)

Uvicorn's default access logger uses synchronous string formatting on every request. Disable `--no-access-log` in high-throughput APIs and emit structured latency logs via middleware.

```python
import json
import time
from typing import Any


class StructuredAccessLogMiddleware:
    def __init__(self, app: Any) -> None:
        self.app = app

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        t0 = time.perf_counter()
        status_code = 500

        async def _send_wrapper(message: dict[str, Any]) -> None:
            nonlocal status_code
            if message["type"] == "http.response.start":
                status_code = message["status"]
            await send(message)

        try:
            await self.app(scope, receive, _send_wrapper)
        finally:
            dur_ms = (time.perf_counter() - t0) * 1000.0
            print(json.dumps({
                "method": scope["method"],
                "path": scope["path"],
                "status": status_code,
                "duration_ms": round(dur_ms, 2),
            }))
```

---

### Scenario 15: Graceful Lifespan Resource Pool (`httpx.AsyncClient` + DB Pool)

```python
from contextlib import asynccontextmanager
import httpx
from fastapi import FastAPI


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Startup: create 1 shared HTTPX connection pool for the entire worker
    app.state.http = httpx.AsyncClient(
        limits=httpx.Limits(max_connections=100, max_keepalive_connections=20),
        timeout=httpx.Timeout(5.0),
    )
    try:
        yield
    finally:
        # Shutdown: drain and close sockets cleanly on SIGTERM
        await app.state.http.aclose()
```

---

### Scenario 16: Automated ASGI Contract & Streaming Test (`httpx.ASGITransport`)

Test any ASGI 3.0 app (including raw callables and middleware) in-process at microsecond speed without binding a TCP port.

```python
import asyncio
import httpx


async def verify_asgi_app() -> None:
    # Using raw_asgi_app from Scenario 1
    transport = httpx.ASGITransport(app=raw_asgi_app)
    async with httpx.AsyncClient(transport=transport, base_url="http://testserver") as client:
        resp = await client.post("/echo", content=b'{"ok":true}')
        assert resp.status_code == 200
        data = resp.json()
        assert data["body_bytes"] == 11
        print("ASGI in-process test passed:", data)
```


---

## Production Topology: Reverse Proxies, Gunicorn Signals & Slow-Consumer Protection

### 1. Nginx -> Gunicorn/Uvicorn -> ASGI Timeout Alignment Matrix

A mismatch of just 1 second in keep-alive or read timeouts across proxy layers causes phantom `502 Bad Gateway` and `504 Gateway Timeout` errors:

| Layer | Setting | Recommended Value | Alignment Rule |
| :--- | :--- | :--- | :--- |
| **AWS ALB / Cloud LB** | Idle timeout | `60s` | Outer boundary |
| **Nginx Upstream** | `keepalive_timeout` | `65s` | Must exceed ALB idle timeout (`60s + 5s`) |
| **Nginx -> Uvicorn** | `proxy_read_timeout` | `30s` | Must exceed app route SLA |
| **Uvicorn / Hypercorn** | `--timeout-keep-alive` | `65s` | Must exceed Nginx/ALB idle timeout to prevent FIN/SYN race |
| **Uvicorn** | `--timeout-graceful-shutdown` | `20s` | Must be `< terminationGracePeriodSeconds - preStop_sleep` |
| **Kubernetes Pod** | `preStop` + `terminationGracePeriodSeconds` | `sleep 5` + `30s` | Lets kube-proxy remove pod endpoints before `SIGTERM` hits Uvicorn |

```nginx
# Production Nginx reverse proxy snippet for ASGI (HTTP + WebSocket + SSE)
upstream asgi_backend {
    server unix:/run/uvicorn/app.sock fail_timeout=0;
    keepalive 64;
}

server {
    listen 443 ssl http2;
    server_name api.example.com;

    location / {
        proxy_pass http://asgi_backend;
        proxy_http_version 1.1;
        proxy_set_header Connection "";           # Enable upstream keepalive!
        proxy_set_header Host $http_host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 30s;
        proxy_buffering off;                      # Required for SSE / streaming responses
    }
}
```

---

### Scenario 17: ASGI Request Body Size Limiter Middleware (HTTP `413` Before Buffering)

Protect workers from memory exhaustion attacks (`Content-Length: 2GB` or chunked-encoding floods) at the raw ASGI layer before FastAPI/Pydantic reads the body.

```python
from typing import Any


class MaxBodySizeMiddleware:
    def __init__(self, app: Any, max_bytes: int = 10 * 1024 * 1024) -> None:
        self.app = app
        self.max_bytes = max_bytes

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        # Fast-reject via Content-Length header if present
        headers = dict(scope.get("headers", []))
        content_length = headers.get(b"content-length")
        if content_length and int(content_length) > self.max_bytes:
            await self._send_413(send)
            return

        received = 0

        async def _guarded_receive() -> dict[str, Any]:
            nonlocal received
            msg = await receive()
            if msg["type"] == "http.request":
                received += len(msg.get("body", b""))
                if received > self.max_bytes:
                    raise ValueError("Payload too large")
            return msg

        try:
            await self.app(scope, _guarded_receive, send)
        except ValueError:
            await self._send_413(send)

    @staticmethod
    async def _send_413(send: Any) -> None:
        body = b'{"error":"Payload Too Large"}'
        await send({
            "type": "http.response.start",
            "status": 413,
            "headers": [(b"content-type", b"application/json"), (b"content-length", str(len(body)).encode())],
        })
        await send({"type": "http.response.body", "body": body, "more_body": False})
```

---

### Scenario 18: ASGI Request Timeout Middleware (Clean HTTP `504` on Hung Downstream Calls)

```python
import asyncio
from typing import Any


class RequestTimeoutMiddleware:
    def __init__(self, app: Any, timeout_s: float = 10.0) -> None:
        self.app = app
        self.timeout_s = timeout_s

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        response_started = False

        async def _tracked_send(msg: dict[str, Any]) -> None:
            nonlocal response_started
            if msg["type"] == "http.response.start":
                response_started = True
            await send(msg)

        try:
            await asyncio.wait_for(self.app(scope, receive, _tracked_send), timeout=self.timeout_s)
        except asyncio.TimeoutError:
            if not response_started:
                body = b'{"error":"Gateway Timeout"}'
                await send({
                    "type": "http.response.start",
                    "status": 504,
                    "headers": [(b"content-type", b"application/json")],
                })
                await send({"type": "http.response.body", "body": body, "more_body": False})
```

---

### Scenario 19: Custom `UvicornWorker` Subclass for Gunicorn

When running Gunicorn, you cannot pass Uvicorn-specific flags like `--limit-concurrency` directly via Gunicorn CLI. Subclass `UvicornWorker` and override `CONFIG_KWARGS`.

```python
from uvicorn.workers import UvicornWorker


class HardenedUvicornWorker(UvicornWorker):
    """Custom Gunicorn worker enforcing concurrency caps and proxy trust."""

    CONFIG_KWARGS = {
        "loop": "auto",
        "http": "auto",
        "limit_concurrency": 250,
        "timeout_keep_alive": 65,
        "proxy_headers": True,
        "forwarded_allow_ips": "10.0.0.0/8",
        "access_log": False,
    }
```

---

### Scenario 20: WebSocket Broadcast Hub with Bounded Per-Client Queues (Slow-Consumer Protection)

In naive WebSocket broadcast loops (`for ws in clients: await ws.send_text(msg)`), **one** slow mobile client on 3G stalls the broadcast for every other connected user. Give each client a bounded `asyncio.Queue` and drop/disconnect slow consumers.

```python
import asyncio
from dataclasses import dataclass, field


@dataclass
class ClientSession:
    client_id: str
    queue: asyncio.Queue[str] = field(default_factory=lambda: asyncio.Queue(maxsize=64))


class BroadcastHub:
    def __init__(self) -> None:
        self.clients: dict[str, ClientSession] = {}

    def register(self, client_id: str) -> ClientSession:
        sess = ClientSession(client_id=client_id)
        self.clients[client_id] = sess
        return sess

    def unregister(self, client_id: str) -> None:
        self.clients.pop(client_id, None)

    def publish_nonblocking(self, message: str) -> list[str]:
        """Pushes to all clients without awaiting; returns slow clients to evict."""
        evict: list[str] = []
        for cid, sess in self.clients.items():
            try:
                sess.queue.put_nowait(message)
            except asyncio.QueueFull:
                evict.append(cid)
        for cid in evict:
            self.unregister(cid)
        return evict
```

---

### Scenario 21: `ContextVar` Request-ID Propagation Across Async Tasks & Thread Pools

```python
import asyncio
import contextvars
import uuid
from typing import Any

request_id_ctx: contextvars.ContextVar[str] = contextvars.ContextVar("request_id", default="-")


class RequestIDMiddleware:
    def __init__(self, app: Any) -> None:
        self.app = app

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        req_id = uuid.uuid4().hex[:12]
        token = request_id_ctx.set(req_id)

        async def _send_with_header(msg: dict[str, Any]) -> None:
            if msg["type"] == "http.response.start":
                headers = list(msg.get("headers", []))
                headers.append((b"x-request-id", req_id.encode("ascii")))
                msg = {**msg, "headers": headers}
            await send(msg)

        try:
            await self.app(scope, receive, _send_with_header)
        finally:
            request_id_ctx.reset(token)


def sync_helper_reads_ctx() -> str:
    # asyncio.to_thread automatically copies the current contextvars.Context!
    return f"worker-saw-req={request_id_ctx.get()}"


async def handler_using_thread() -> str:
    return await asyncio.to_thread(sync_helper_reads_ctx)
```

---

### Scenario 22: Zero-Downtime Gunicorn Signal Controller (`SIGHUP`, `SIGTTIN`, `SIGTTOU`)

```python
import os
import signal
from pathlib import Path


def send_gunicorn_signal(pid_file: Path, sig: signal.Signals) -> None:
    """Sends lifecycle signals to a running Gunicorn master process."""
    master_pid = int(pid_file.read_text(encoding="utf-8").strip())
    os.kill(master_pid, sig)


# Examples (Unix/Linux):
# send_gunicorn_signal(Path("/run/gunicorn.pid"), signal.SIGHUP)   # Zero-downtime code reload
# send_gunicorn_signal(Path("/run/gunicorn.pid"), signal.SIGTTIN)  # Scale up +1 worker
# send_gunicorn_signal(Path("/run/gunicorn.pid"), signal.SIGTTOU)  # Scale down -1 worker
```

---

### Scenario 23: Inspecting `h2` HTTP/2 Connection State & HPACK Compression

```python
try:
    import h2.config
    import h2.connection
except ImportError:
    h2 = None


def demo_h2_hpack_state_machine() -> None:
    if h2 is None:
        print("h2 not installed")
        return

    client_conn = h2.connection.H2Connection(
        config=h2.config.H2Configuration(client_side=True)
    )
    server_conn = h2.connection.H2Connection(
        config=h2.config.H2Configuration(client_side=False)
    )

    client_conn.initiate_connection()
    server_conn.initiate_connection()

    # Client sends headers on stream 1
    client_conn.send_headers(
        stream_id=1,
        headers=[
            (":method", "GET"),
            (":path", "/api/v1/health"),
            (":authority", "api.example.com"),
            (":scheme", "https"),
            ("user-agent", "bench/1.0"),
        ],
        end_stream=True,
    )
    wire_bytes = client_conn.data_to_send()
    events = server_conn.receive_data(wire_bytes)
    print(f"HTTP/2 wire bytes={len(wire_bytes)}, server events={[type(e).__name__ for e in events]}")


if __name__ == "__main__":
    demo_h2_hpack_state_machine()
```

---

### Scenario 24: `root_path` Behind Path-Stripping Reverse Proxies (`/api/v1` -> `/`)

When Nginx strips `/api/v1` before forwarding to Uvicorn (`proxy_pass http://asgi_backend/;`), OpenAPI `/docs` breaks unless `--root-path /api/v1` is configured.

```python
import uvicorn


def run_behind_path_prefix() -> None:
    uvicorn.run(
        "app:app",
        host="127.0.0.1",
        port=8000,
        root_path="/api/v1",
        proxy_headers=True,
    )
```


---

## Deep Dive: ASGI Extensions, HTTP/3 QUIC (`aioquic`) & Kubernetes Probe Draining

### 1. ASGI `scope["extensions"]` & Modern Protocol Features

| Extension Key | Supported By | Purpose |
| :--- | :--- | :--- |
| `tls` | Hypercorn (and Uvicorn with custom TLS) | Exposes TLS version, cipher suite, and peer client certificate (`peercert`) for mTLS auth. |
| `http.response.informational` | Hypercorn (HTTP/2 & HTTP/3) | Sends `103 Early Hints` (`Link: </app.css>; rel=preload`) before the main `200 OK` response is ready. |
| `http.response.pathsend` | Hypercorn / Uvicorn extensions | Offloads static file sending to OS `sendfile()` without copying bytes into Python. |
| `websocket.http.response` | Hypercorn / Uvicorn (`wsproto`) | Allows rejecting a WebSocket handshake with a custom HTTP status/body (e.g., `401 Unauthorized`). |

---

### 2. Kubernetes `/healthz` (Liveness) vs `/readyz` (Readiness + Graceful Drain)

Never point both `livenessProbe` and `readinessProbe` at the same endpoint, and never run database queries in `livenessProbe` (a transient DB hiccup would cause Kubernetes to kill-loop every pod!).

- **`/healthz` (Liveness)**: Returns `200 OK` as long as the Python event loop is alive and responsive.
- **`/readyz` (Readiness)**: Returns `200 OK` only if dependencies (DB pool, model weights) are initialized **and** the pod is not draining (`SIGTERM` received). Returning `503` on `/readyz` immediately removes the pod from kube-proxy/Service endpoints while in-flight requests finish cleanly.

---

### Scenario 25: Readiness Drain Gate for Zero-Drop Kubernetes Rolling Updates

```python
import signal
from typing import Any


class ReadinessDrainApp:
    def __init__(self, inner_app: Any) -> None:
        self.inner_app = inner_app
        self.draining = False

    def start_drain(self) -> None:
        self.draining = True

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] == "http" and scope["path"] == "/readyz":
            status = 503 if self.draining else 200
            body = b'{"status":"draining"}' if self.draining else b'{"status":"ready"}'
            await send({
                "type": "http.response.start",
                "status": status,
                "headers": [(b"content-type", b"application/json")],
            })
            await send({"type": "http.response.body", "body": body, "more_body": False})
            return

        if scope["type"] == "http" and scope["path"] == "/healthz":
            await send({
                "type": "http.response.start",
                "status": 200,
                "headers": [(b"content-type", b"text/plain")],
            })
            await send({"type": "http.response.body", "body": b"ok", "more_body": False})
            return

        await self.inner_app(scope, receive, send)
```

---

### Scenario 26: Inspecting mTLS Client Certificates via ASGI `scope["extensions"]["tls"]`

```python
from typing import Any


async def mtls_aware_asgi_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "http":
        return

    tls_info = scope.get("extensions", {}).get("tls", {})
    client_cert = tls_info.get("client_cert_name")
    tls_version = tls_info.get("tls_version")

    body = f"tls_version={tls_version}, client_cert={client_cert}".encode("utf-8")
    await send({
        "type": "http.response.start",
        "status": 200,
        "headers": [(b"content-type", b"text/plain")],
    })
    await send({"type": "http.response.body", "body": body, "more_body": False})
```

---

### Scenario 27: Advertising HTTP/3 (`aioquic`) via `Alt-Svc` Middleware

Browsers discover HTTP/3 over UDP when an HTTP/2 response includes the `Alt-Svc` header.

```python
from typing import Any


class HTTP3AltSvcMiddleware:
    def __init__(self, app: Any, port: int = 443, max_age: int = 86400) -> None:
        self.app = app
        self.alt_svc = f'h3=":{port}"; ma={max_age}'.encode("ascii")

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        async def _inject_alt_svc(msg: dict[str, Any]) -> None:
            if msg["type"] == "http.response.start":
                headers = list(msg.get("headers", []))
                headers.append((b"alt-svc", self.alt_svc))
                msg = {**msg, "headers": headers}
            await send(msg)

        await self.app(scope, receive, _inject_alt_svc)
```

---

### Scenario 28: Sending `103 Early Hints` with Hypercorn (`http.response.informational`)

```python
from typing import Any


async def early_hints_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "http":
        return

    extensions = scope.get("extensions", {})
    if "http.response.informational" in extensions:
        await send({
            "type": "http.response.informational",
            "status": 103,
            "headers": [
                (b"link", b"</static/app.css>; rel=preload; as=style"),
                (b"link", b"</static/bundle.js>; rel=preload; as=script"),
            ],
        })

    # Simulate backend DB/template rendering before sending 200 OK
    await send({
        "type": "http.response.start",
        "status": 200,
        "headers": [(b"content-type", b"text/html")],
    })
    await send({"type": "http.response.body", "body": b"<h1>Loaded</h1>", "more_body": False})
```

---

### Scenario 29: Hypercorn `asyncio.run(serve(...))` Multi-Protocol Launcher

```python
import asyncio
from hypercorn.asyncio import serve
from hypercorn.config import Config


async def hello_asgi(scope, receive, send) -> None:
    if scope["type"] == "http":
        await send({"type": "http.response.start", "status": 200, "headers": [(b"content-type", b"text/plain")]})
        await send({"type": "http.response.body", "body": b"Hypercorn HTTP/2 + HTTP/3", "more_body": False})


async def launch_hypercorn() -> None:
    cfg = Config()
    cfg.bind = ["127.0.0.1:8443"]
    cfg.alpn_protocols = ["h2", "http/1.1"]
    cfg.keep_alive_timeout = 65.0
    shutdown_event = asyncio.Event()
    await serve(hello_asgi, cfg, shutdown_trigger=shutdown_event.wait)
```

---

### Scenario 30: Detecting Slow Asyncio Callbacks (`slow_callback_duration`)

In staging/CI, enable `loop.set_debug(True)` and `loop.slow_callback_duration = 0.05` to log any coroutine step that blocks the event loop for > 50 ms.

```python
import asyncio


async def configure_slow_callback_warning(threshold_s: float = 0.05) -> None:
    loop = asyncio.get_running_loop()
    loop.set_debug(True)
    loop.slow_callback_duration = threshold_s
```

---

### Scenario 31: Streaming Large File Downloads Without RAM Spikes

```python
from pathlib import Path
from typing import Any


async def stream_file_asgi(file_path: Path, send: Any, chunk_size: int = 65_536) -> None:
    size = file_path.stat().st_size
    await send({
        "type": "http.response.start",
        "status": 200,
        "headers": [
            (b"content-type", b"application/octet-stream"),
            (b"content-length", str(size).encode("ascii")),
        ],
    })
    with file_path.open("rb") as f:
        while chunk := f.read(chunk_size):
            await send({"type": "http.response.body", "body": chunk, "more_body": True})
    await send({"type": "http.response.body", "body": b"", "more_body": False})
```

---

### Scenario 32: `unittest` Suite for Raw ASGI Lifespan, Proxy Trust & Body Limits

```python
import asyncio
import unittest
import httpx


class TestASGIMiddlewareStack(unittest.TestCase):
    def test_max_body_size_rejects_large_payload(self) -> None:
        async def _inner(scope, receive, send) -> None:
            while True:
                msg = await receive()
                if not msg.get("more_body", False):
                    break
            await send({"type": "http.response.start", "status": 200, "headers": []})
            await send({"type": "http.response.body", "body": b"ok", "more_body": False})

        # Uses MaxBodySizeMiddleware from Scenario 17
        guarded = MaxBodySizeMiddleware(_inner, max_bytes=16)

        async def _run() -> int:
            transport = httpx.ASGITransport(app=guarded)
            async with httpx.AsyncClient(transport=transport, base_url="http://test") as client:
                resp = await client.post("/upload", content=b"x" * 100)
                return resp.status_code

        status = asyncio.run(_run())
        self.assertEqual(status, 413)


if __name__ == "__main__":
    unittest.main()
```


---

## Deep Dive: Server Selection Matrix, Protocol Compliance & Zero-Overhead CORS

### 1. ASGI Server Comparison Matrix

| Server | Event Loop | HTTP/1.1 Parser | HTTP/2 | HTTP/3 (QUIC) | Worker Model | Best Fit |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Uvicorn** | `uvloop` / `asyncio` | `httptools` (`llhttp`) / `h11` | No (use proxy) | No | Single-process or Gunicorn `UvicornWorker` | Default high-throughput HTTP/1.1 + WebSocket behind Nginx/ALB |
| **Hypercorn** | `uvloop` / `asyncio` / `trio` | `h11` | Yes (`h2`) | Yes (`aioquic`) | Built-in multi-worker (`--workers`) | Direct HTTP/2, HTTP/3, gRPC-over-ASGI, or `trio` apps |
| **Granian** | Rust `tokio` | Rust `hyper` | Yes (`hyper`) | No | Rust multi-thread + Python workers | Ultra-low-overhead HTTP/1.1 & HTTP/2 |
| **Daphne** | Twisted `asyncio` reactor | Twisted HTTP | Yes | No | Single-process | Legacy Django Channels deployments |

---

### Scenario 33: Typed Lifespan State (`scope["state"]`) Sharing Across Workers

ASGI 3.0's `lifespan` protocol passes a mutable `scope["state"]` dictionary that is shallow-copied into every incoming HTTP/WebSocket `scope["state"]`.

```python
from typing import Any, TypedDict


class AppState(TypedDict):
    db_pool_ready: bool
    model_version: str


async def typed_lifespan_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] == "lifespan":
        while True:
            msg = await receive()
            if msg["type"] == "lifespan.startup":
                scope["state"]["db_pool_ready"] = True
                scope["state"]["model_version"] = "v2.4.1"
                await send({"type": "lifespan.startup.complete"})
            elif msg["type"] == "lifespan.shutdown":
                scope["state"]["db_pool_ready"] = False
                await send({"type": "lifespan.shutdown.complete"})
                return
    elif scope["type"] == "http":
        state: AppState = scope["state"]
        body = f"version={state['model_version']}".encode("utf-8")
        await send({"type": "http.response.start", "status": 200, "headers": [(b"content-type", b"text/plain")]})
        await send({"type": "http.response.body", "body": body, "more_body": False})
```

---

### Scenario 34: Strict `204 No Content` & `304 Not Modified` Protocol Compliance

In HTTP/1.1 and HTTP/2 (`h2`), sending a non-empty `body` or `Content-Length > 0` on a `204` or `304` response is a protocol violation (`h11.LocalProtocolError` / `h2.exceptions.ProtocolError`).

```python
from typing import Any


async def send_empty_status(send: Any, status: int) -> None:
    """Safely sends 204/304 responses without violating h11/h2 framing rules."""
    assert status in (204, 304)
    await send({
        "type": "http.response.start",
        "status": status,
        "headers": [(b"cache-control", b"max-age=60")],
    })
    await send({"type": "http.response.body", "body": b"", "more_body": False})
```

---

### Scenario 35: Zero-Overhead ASGI CORS Preflight Middleware

Handle `OPTIONS` preflight requests directly at the ASGI layer without invoking Pydantic/FastAPI routing.

```python
from typing import Any


class FastCORSMiddleware:
    def __init__(self, app: Any, allowed_origin: str = "https://app.example.com") -> None:
        self.app = app
        self.allowed_origin = allowed_origin.encode("ascii")

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        cors_headers = [
            (b"access-control-allow-origin", self.allowed_origin),
            (b"access-control-allow-methods", b"GET, POST, PUT, DELETE, OPTIONS"),
            (b"access-control-allow-headers", b"Authorization, Content-Type"),
            (b"access-control-max-age", b"86400"),
        ]

        if scope["method"] == "OPTIONS":
            await send({"type": "http.response.start", "status": 204, "headers": cors_headers})
            await send({"type": "http.response.body", "body": b"", "more_body": False})
            return

        async def _add_cors(msg: dict[str, Any]) -> None:
            if msg["type"] == "http.response.start":
                msg = {**msg, "headers": list(msg.get("headers", [])) + cors_headers}
            await send(msg)

        await self.app(scope, receive, _add_cors)
```

---

### Scenario 36: `h11` Strict HTTP/1.1 State Machine vs Request Smuggling Protection

`h11` and `llhttp` (`httptools`) both reject ambiguous `Content-Length` + `Transfer-Encoding: chunked` headers (RFC 9112 request smuggling vectors).

```python
try:
    import h11
except ImportError:
    h11 = None


def test_h11_smuggling_rejection() -> None:
    if h11 is None:
        return
    conn = h11.Connection(h11.SERVER)
    # Conflicting Content-Length and Transfer-Encoding
    bad_req = (
        b"POST / HTTP/1.1\r\n"
        b"Host: localhost\r\n"
        b"Content-Length: 5\r\n"
        b"Transfer-Encoding: chunked\r\n\r\n"
    )
    conn.receive_data(bad_req)
    try:
        conn.next_event()
    except h11.RemoteProtocolError as exc:
        print("h11 rejected ambiguous framing:", exc)


if __name__ == "__main__":
    test_h11_smuggling_rejection()
```

---

### Scenario 37: Production ASGI Server Pre-Flight Checklist

| Check | Target | Why |
| :--- | :--- | :--- |
| Event Loop | `uvloop` (Linux/macOS) | 2×–4× faster I/O & timer scheduling |
| HTTP Parser | `httptools` (`llhttp`) | C-speed zero-copy header parsing |
| Keep-Alive | `--timeout-keep-alive 65` | Prevents 502 race with 60s ALB/Nginx |
| Concurrency Cap | `--limit-concurrency 200` | Sheds load with 503 before OOM |
| Proxy Trust | `--forwarded-allow-ips <CIDR>` | Prevents `X-Forwarded-For` IP spoofing |
| Graceful Drain | `preStop` + `--timeout-graceful-shutdown` | Zero dropped requests on K8s deploy |
| Access Logs | `--no-access-log` + async middleware | Avoids sync logging bottleneck at high RPS |
| Worker Recycling | Gunicorn `max_requests` + `jitter` | Caps native C-extension memory growth |


---

### Scenario 38: Structured Concurrency Inside ASGI Handlers (`asyncio.TaskGroup`)

In Python 3.11+, `asyncio.TaskGroup` guarantees that if one upstream fan-out call fails, all sibling tasks are cancelled cleanly before returning `500`/`502`—preventing orphaned background tasks from leaking memory.

```python
import asyncio
from typing import Any


async def fanout_asgi_handler(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "http":
        return

    async def _fetch_profile() -> str:
        await asyncio.sleep(0.02)
        return "profile:ok"

    async def _fetch_perms() -> str:
        await asyncio.sleep(0.03)
        return "perms:admin"

    async with asyncio.TaskGroup() as tg:
        t1 = tg.create_task(_fetch_profile())
        t2 = tg.create_task(_fetch_perms())

    body = f"{t1.result()}|{t2.result()}".encode("utf-8")
    await send({"type": "http.response.start", "status": 200, "headers": [(b"content-type", b"text/plain")]})
    await send({"type": "http.response.body", "body": body, "more_body": False})
```

---

### Scenario 39: Rejecting Unauthorized WebSocket Handshakes with Custom HTTP Status (`401`)

Using the ASGI `websocket.http.response` extension (supported by Hypercorn and Uvicorn `--ws wsproto`), you can return a JSON `401` body instead of an opaque TCP reset.

```python
from typing import Any


async def auth_ws_app(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "websocket":
        return

    headers = dict(scope.get("headers", []))
    token = headers.get(b"authorization", b"")
    if token != b"Bearer valid-token":
        if "websocket.http.response" in scope.get("extensions", {}):
            await send({
                "type": "websocket.http.response.start",
                "status": 401,
                "headers": [(b"content-type", b"application/json")],
            })
            await send({
                "type": "websocket.http.response.body",
                "body": b'{"error":"Unauthorized WebSocket"}',
                "more_body": False,
            })
        else:
            await send({"type": "websocket.close", "code": 4001})
        return

    await send({"type": "websocket.accept"})
    await send({"type": "websocket.close", "code": 1000})
```

---

### Scenario 40: Custom Uvicorn `log_config` (`logging.config.dictConfig`)

Disable Uvicorn's noisy `uvicorn.access` logger while keeping `uvicorn.error` at `INFO` with ISO timestamps.

```python
from typing import Any


UVICORN_PROD_LOG_CONFIG: dict[str, Any] = {
    "version": 1,
    "disable_existing_loggers": False,
    "formatters": {
        "default": {
            "format": "%(asctime)s %(levelname)s [%(name)s] %(message)s",
            "datefmt": "%Y-%m-%dT%H:%M:%S%z",
        }
    },
    "handlers": {
        "stdout": {
            "class": "logging.StreamHandler",
            "formatter": "default",
            "stream": "ext://sys.stdout",
        }
    },
    "loggers": {
        "uvicorn": {"handlers": ["stdout"], "level": "INFO", "propagate": False},
        "uvicorn.error": {"handlers": ["stdout"], "level": "INFO", "propagate": False},
        "uvicorn.access": {"handlers": [], "level": "WARNING", "propagate": False},
    },
}
```

---

### Scenario 41: ASGI `GZip` Compression Pitfall & Streaming Chunk Threshold

Compressing tiny JSON payloads (`< 500` bytes) wastes CPU and can *increase* size. Compressing SSE (`text/event-stream`) buffers events and breaks real-time delivery. Always skip compression for `text/event-stream` and responses `< 512` bytes.

```python
import gzip
from typing import Any


class SafeGZipMiddleware:
    def __init__(self, app: Any, minimum_size: int = 512) -> None:
        self.app = app
        self.minimum_size = minimum_size

    async def __call__(self, scope: dict[str, Any], receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        req_headers = dict(scope.get("headers", []))
        if b"gzip" not in req_headers.get(b"accept-encoding", b"").lower():
            await self.app(scope, receive, send)
            return

        start_msg: dict[str, Any] = {}
        skip_compress = False

        async def _gzip_send(msg: dict[str, Any]) -> None:
            nonlocal start_msg, skip_compress
            if msg["type"] == "http.response.start":
                hdrs = dict(msg.get("headers", []))
                ctype = hdrs.get(b"content-type", b"")
                if b"text/event-stream" in ctype:
                    skip_compress = True
                    await send(msg)
                    return
                start_msg = msg
            elif msg["type"] == "http.response.body":
                if skip_compress:
                    await send(msg)
                    return
                body = msg.get("body", b"")
                if not msg.get("more_body", False) and len(body) >= self.minimum_size:
                    compressed = gzip.compress(body, compresslevel=5)
                    hdrs = [
                        (k, v)
                        for k, v in start_msg.get("headers", [])
                        if k.lower() != b"content-length"
                    ]
                    hdrs.append((b"content-encoding", b"gzip"))
                    hdrs.append((b"content-length", str(len(compressed)).encode("ascii")))
                    await send({**start_msg, "headers": hdrs})
                    await send({"type": "http.response.body", "body": compressed, "more_body": False})
                else:
                    await send(start_msg)
                    await send(msg)

        await self.app(scope, receive, _gzip_send)
```

---

### Scenario 42: Uvicorn Multi-Worker Supervisor (`Multiprocess`) vs Single-Process Container

In Kubernetes, run **1 worker per pod** (`uvicorn app:app --workers 1`) and let the HPA scale pods—avoiding double-scheduling overhead and allowing accurate per-pod CPU/memory metrics. On bare-metal VMs, use `uvicorn --workers N` or Gunicorn `UvicornWorker` so `N` processes share the bound socket file descriptor via `SO_REUSEPORT` / inherited `fd`.


---

### Scenario 43: WebSocket Keepalive (`ws_ping_interval` / `ws_ping_timeout`) Behind NAT/Firewalls

Idle WebSocket connections are silently dropped by AWS NAT Gateways and corporate proxies after 60–350 seconds without sending a TCP `FIN`. Configure Uvicorn's protocol-level ping/pong frames (`ws_ping_interval=20.0`, `ws_ping_timeout=20.0`) or Hypercorn's `websocket_ping_interval=20.0` so dead peers are detected and cleaned up within 40 seconds.

```python
import uvicorn


def run_ws_with_keepalive() -> None:
    uvicorn.run(
        "app:app",
        host="0.0.0.0",
        port=8000,
        ws="websockets",
        ws_ping_interval=20.0,
        ws_ping_timeout=20.0,
        ws_max_size=1_048_576,  # 1 MiB max frame size to prevent OOM
    )
```

---

### Scenario 44: Failing Fast on `lifespan.startup.failed`

If a database or ML weight load fails during startup, emit `lifespan.startup.failed` with a clear message so Uvicorn/Hypercorn aborts immediately (non-zero exit code) instead of serving 500s on a broken pod.

```python
from typing import Any


async def fail_fast_lifespan(scope: dict[str, Any], receive: Any, send: Any) -> None:
    if scope["type"] != "lifespan":
        return
    while True:
        msg = await receive()
        if msg["type"] == "lifespan.startup":
            try:
                # Simulate critical dependency check
                raise ConnectionError("Primary PostgreSQL unreachable")
            except Exception as exc:
                await send({"type": "lifespan.startup.failed", "message": str(exc)})
                return
        elif msg["type"] == "lifespan.shutdown":
            await send({"type": "lifespan.shutdown.complete"})
            return
```

---

### Scenario 45: `uvicorn` `ws_max_queue` & `h11_max_incomplete_event_size` Hardening

Protect public-facing ASGI servers from slow-loris header attacks and unbounded WebSocket receive queues by capping `h11_max_incomplete_event_size` (default 16 KiB) and `ws_max_queue` (default 32 messages).


---

### Scenario 46: `uvicorn` `Server` Multi-Port / Dual-Stack Binding & Custom Socket Injection

When binding privileged ports (`80`/`443`) via systemd socket activation (`LISTEN_FDS`), pass pre-bound `socket.socket` objects directly to `server.serve(sockets=[sock])` so the Python process never needs `root` privileges.

```python
import asyncio
import socket
import uvicorn


async def serve_on_prebound_socket(app) -> None:
    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    sock.bind(("127.0.0.1", 0))
    sock.listen(128)
    sock.setblocking(False)

    config = uvicorn.Config(app, log_level="warning")
    server = uvicorn.Server(config)
    task = asyncio.create_task(server.serve(sockets=[sock]))
    await asyncio.sleep(0.1)
    server.should_exit = True
    await task
    sock.close()
```

---

### Scenario 47: `Hypercorn` Multi-Domain SNI & `root_path` Behind Envoy / Traefik

```python
from hypercorn.config import Config


def configure_hypercorn_behind_envoy() -> Config:
    cfg = Config()
    cfg.bind = ["0.0.0.0:8000"]
    cfg.root_path = "/payments"
    cfg.use_reloader = False
    cfg.accesslog = None  # Offload access logs to Envoy sidecar
    cfg.errorlog = "-"
    cfg.loglevel = "INFO"
    return cfg
```
